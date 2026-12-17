-- Shared kitchens: every write is serialized, version checked and idempotent.
create schema if not exists private;
revoke all on schema private from public, anon;
grant usage on schema private to authenticated;

create table public.kitchens (
 id uuid primary key, name text not null check (length(trim(name)) between 1 and 80),
 owner_id uuid not null references auth.users(id) on delete cascade,
 revision bigint not null default 0,
 state jsonb not null default '{"stock":[],"shopping":[],"plans":[]}',
 updated_at timestamptz not null default now()
);
create index kitchens_owner_idx on public.kitchens(owner_id);
create table public.kitchen_members (
 kitchen_id uuid not null references public.kitchens on delete cascade,
 user_id uuid not null references auth.users on delete cascade,
 role text not null check (role in ('owner','editor')),
 primary key(kitchen_id,user_id)
);
create index kitchen_members_user_idx on public.kitchen_members(user_id);
create table public.kitchen_invites (
 token_hash text primary key, kitchen_id uuid not null references public.kitchens on delete cascade,
 expires_at timestamptz not null, used_by uuid references auth.users on delete set null,
 used_at timestamptz
);
create index kitchen_invites_kitchen_idx on public.kitchen_invites(kitchen_id);
create index kitchen_invites_user_idx on public.kitchen_invites(used_by);
create table public.kitchen_operations (
 kitchen_id uuid not null references public.kitchens on delete cascade,
 operation_id uuid not null, actor_id uuid references auth.users on delete set null,
 description text not null, created_at timestamptz not null default now(),
 primary key(kitchen_id,operation_id)
);
create index kitchen_operations_actor_idx on public.kitchen_operations(actor_id);
create index kitchen_operations_recent_idx on public.kitchen_operations(kitchen_id,created_at desc);
alter table public.kitchens enable row level security;
alter table public.kitchen_members enable row level security;
alter table public.kitchen_invites enable row level security;
alter table public.kitchen_operations enable row level security;
revoke all on public.kitchens,public.kitchen_members,public.kitchen_invites,public.kitchen_operations from anon,authenticated;
grant select on public.kitchens,public.kitchen_members,public.kitchen_operations to authenticated;
create policy own_membership on public.kitchen_members for select to authenticated using(user_id=(select auth.uid()));
create policy member_kitchen on public.kitchens for select to authenticated using(id in (select kitchen_id from public.kitchen_members where user_id=(select auth.uid())));
create policy member_activity on public.kitchen_operations for select to authenticated using(kitchen_id in (select kitchen_id from public.kitchen_members where user_id=(select auth.uid())));

create function private.kitchen_snapshot(kid uuid) returns jsonb
language plpgsql security definer set search_path='' as $$
declare result jsonb;
begin
 if auth.uid() is null or not exists(select 1 from public.kitchen_members where kitchen_id=kid and user_id=auth.uid()) then
  raise exception 'Bu mutfağa erişiminiz yok.' using errcode='42501';
 end if;
 select to_jsonb(k) || jsonb_build_object(
  'members',(select coalesce(jsonb_agg(jsonb_build_object('id',m.user_id,'role',m.role,'name',coalesce(p.display_name,p.username,'Üye'))),'[]') from public.kitchen_members m left join public.profiles p on p.id=m.user_id where m.kitchen_id=kid),
  'activity',(select coalesce(jsonb_agg(a),'[]') from (select o.description,o.created_at,coalesce(p.display_name,p.username,'Üye') as actor from public.kitchen_operations o left join public.profiles p on p.id=o.actor_id where o.kitchen_id=kid order by o.created_at desc limit 20) a)
 ) into result from public.kitchens k where k.id=kid;
 return result;
end $$;

create function private.kitchen_action(action text, kid uuid, expected_revision bigint, operation_id uuid, payload jsonb)
returns jsonb language plpgsql security definer set search_path='' as $$
declare uid uuid:=auth.uid(); k public.kitchens; inv public.kitchen_invites; token text;
 state jsonb; bucket text; item jsonb; entry jsonb; row_id text; amount numeric;
 rows jsonb; found_item boolean; target uuid;
begin
 if uid is null then raise exception 'Giriş yapmalısınız.' using errcode='42501'; end if;
 if pg_column_size(payload)>262144 then raise exception 'İşlem çok büyük.'; end if;
 if action='create' then
  insert into public.kitchens(id,name,owner_id) values(kid,trim(payload->>'name'),uid) on conflict(id) do nothing;
  if not exists(select 1 from public.kitchens where id=kid and owner_id=uid) then raise exception 'Bu mutfağa erişiminiz yok.' using errcode='42501'; end if;
  insert into public.kitchen_members values(kid,uid,'owner') on conflict do nothing;
  return private.kitchen_snapshot(kid);
 elsif action='join' then
  select * into inv from public.kitchen_invites where token_hash=encode(extensions.digest(payload->>'token','sha256'),'hex') for update;
  if not found or inv.expires_at<now() or (inv.used_at is not null and inv.used_by is distinct from uid) then raise exception 'Davet geçersiz, kullanılmış veya süresi dolmuş.'; end if;
  -- Serialize joining with membership removal and kitchen mutations.
  perform 1 from public.kitchens where id=inv.kitchen_id for update;
  if inv.used_at is not null and not exists(select 1 from public.kitchen_members where kitchen_id=inv.kitchen_id and user_id=uid) then raise exception 'Bu davet daha önce kullanıldı.'; end if;
  insert into public.kitchen_members values(inv.kitchen_id,uid,'editor') on conflict do nothing;
  update public.kitchen_invites set used_by=uid,used_at=coalesce(used_at,now()) where token_hash=inv.token_hash;
  return private.kitchen_snapshot(inv.kitchen_id);
 end if;
 select * into k from public.kitchens where id=kid for update;
 if not found or not exists(select 1 from public.kitchen_members where kitchen_id=kid and user_id=uid) then raise exception 'Bu mutfağa erişiminiz yok.' using errcode='42501'; end if;
 if action='invite' then
  if k.owner_id<>uid then raise exception 'Yalnızca mutfak sahibi davet oluşturabilir.' using errcode='42501'; end if;
  token:=replace(gen_random_uuid()::text,'-','')||replace(gen_random_uuid()::text,'-','');
  insert into public.kitchen_invites(token_hash,kitchen_id,expires_at) values(encode(extensions.digest(token,'sha256'),'hex'),kid,now()+interval '7 days');
  return jsonb_build_object('token',token,'expires_at',now()+interval '7 days');
 elsif action='remove_member' then
  target:=(payload->>'user_id')::uuid;
  if target=k.owner_id or (uid<>k.owner_id and target<>uid) then raise exception 'Bu üyeyi çıkaramazsınız.' using errcode='42501'; end if;
  delete from public.kitchen_members where kitchen_id=kid and user_id=target;
  return jsonb_build_object('removed',true);
 end if;
 if exists(select 1 from public.kitchen_operations o where o.kitchen_id=kid and o.operation_id=kitchen_action.operation_id) then return private.kitchen_snapshot(kid); end if;
 if expected_revision is distinct from k.revision then raise exception 'Mutfak başka bir cihazda güncellendi. Yenileyip tekrar deneyin.' using errcode='40001'; end if;
 state:=k.state;
 if action in ('put_stock','put_shopping','put_plan') then
  bucket:=case action when 'put_stock' then 'stock' when 'put_shopping' then 'shopping' else 'plans' end;
  item:=payload->'item'; row_id:=item->>'id';
  if row_id is null or length(row_id)>64 or coalesce(length(trim(item->>'name')),0) not between 1 and 120 then raise exception 'Ad ve kimlik gerekli.'; end if;
  if bucket in ('stock','shopping') then
   amount:=(item->>'quantity')::numeric;
   if amount is null or not (amount>0 and amount<=1000000) or coalesce(item->>'unit','') not in ('g','kg','ml','l','adet','yemek kaşığı','çay kaşığı','su bardağı') then raise exception 'Geçerli miktar ve birim gerekli.'; end if;
   if bucket='stock' and coalesce(item->>'expiry','')<>'' then perform (item->>'expiry')::date; end if;
  else
   perform (item->>'date')::date;
   if item->>'date' is null then raise exception 'Plan tarihi gerekli.'; end if;
   -- Completion can only be changed through the atomic cook operation.
   if coalesce((item->>'done')::boolean,false) then raise exception 'Yaptım işlemini kullanın.'; end if;
   if exists(select 1 from jsonb_array_elements(state->bucket) e where e->>'id'=row_id and e->>'done'='true') then raise exception 'Tamamlanan plan değiştirilemez.'; end if;
  end if;
  select coalesce(jsonb_agg(e),'[]') into rows from jsonb_array_elements(state->bucket) e where e->>'id'<>row_id;
  if jsonb_array_length(rows)>=1000 then raise exception 'Mutfak liste sınırına ulaştı.'; end if;
  state:=jsonb_set(state,array[bucket],rows||jsonb_build_array(item));
 elsif action in ('delete_stock','delete_shopping','delete_plan') then
  bucket:=case action when 'delete_stock' then 'stock' when 'delete_shopping' then 'shopping' else 'plans' end;
  select coalesce(jsonb_agg(e),'[]') into rows from jsonb_array_elements(state->bucket) e where e->>'id'<>payload->>'id';
  state:=jsonb_set(state,array[bucket],rows);
 elsif action='purchase' then
  select e into item from jsonb_array_elements(state->'shopping') e where e->>'id'=payload->>'id';
  if item is null then raise exception 'Alışveriş ürünü bulunamadı.'; end if;
  item:=item||jsonb_build_object('location',coalesce(payload->>'location','Buzdolabı'),'expiry',coalesce(payload->>'expiry',''));
  if item->>'expiry'<>'' then perform (item->>'expiry')::date; end if;
  state:=jsonb_set(state,'{stock}',(state->'stock')||jsonb_build_array(item));
  select coalesce(jsonb_agg(e),'[]') into rows from jsonb_array_elements(state->'shopping') e where e->>'id'<>payload->>'id';
  state:=jsonb_set(state,'{shopping}',rows);
 elsif action='cook' then
  select e into item from jsonb_array_elements(state->'plans') e where e->>'id'=payload->>'id';
  if item is null or item->>'done'='true' then raise exception 'Plan bulunamadı veya zaten tamamlandı.'; end if;
  if jsonb_typeof(payload->'uses') is distinct from 'array' then raise exception 'Kullanılan miktarlar gerekli.'; end if;
  for entry in select * from jsonb_array_elements(payload->'uses') loop
   amount:=(entry->>'quantity')::numeric; found_item:=false; rows:='[]';
   if amount is null or not(amount>0 and amount<=1000000) then raise exception 'Geçersiz tüketim miktarı.'; end if;
   for item in select * from jsonb_array_elements(state->'stock') loop
    if item->>'id'=entry->>'id' then
     found_item:=true;
     if (item->>'quantity')::numeric<amount then raise exception 'Stok yetersiz. Miktarları yenileyin.'; end if;
     item:=jsonb_set(item,'{quantity}',to_jsonb((item->>'quantity')::numeric-amount));
    end if;
    rows:=rows||jsonb_build_array(item);
   end loop;
   if not found_item then raise exception 'Tüketilecek stok bulunamadı.'; end if;
   state:=jsonb_set(state,'{stock}',rows);
  end loop;
  select jsonb_agg(case when e->>'id'=payload->>'id' then e||'{"done":true}'::jsonb else e end) into rows from jsonb_array_elements(state->'plans') e;
  state:=jsonb_set(state,'{plans}',rows);
 else raise exception 'Bilinmeyen mutfak işlemi.';
 end if;
 if pg_column_size(state)>1048576 then raise exception 'Mutfak kapasitesine ulaşıldı.'; end if;
 update public.kitchens set state=kitchen_action.state,revision=revision+1,updated_at=now() where id=kid;
 insert into public.kitchen_operations values(kid,operation_id,uid,left(coalesce(payload->>'description',action),200),now());
 return private.kitchen_snapshot(kid);
end $$;

create function public.kitchen_snapshot(kid uuid) returns jsonb language sql security invoker set search_path='' as $$ select private.kitchen_snapshot(kid) $$;
create function public.kitchen_action(action text,kid uuid,expected_revision bigint,operation_id uuid,payload jsonb) returns jsonb language sql security invoker set search_path='' as $$ select private.kitchen_action(action,kid,expected_revision,operation_id,payload) $$;
revoke all on function private.kitchen_snapshot(uuid),private.kitchen_action(text,uuid,bigint,uuid,jsonb),public.kitchen_snapshot(uuid),public.kitchen_action(text,uuid,bigint,uuid,jsonb) from public,anon;
grant execute on function private.kitchen_snapshot(uuid),private.kitchen_action(text,uuid,bigint,uuid,jsonb),public.kitchen_snapshot(uuid),public.kitchen_action(text,uuid,bigint,uuid,jsonb) to authenticated;

-- Public recipes retain the existing owner/published RLS policies.
alter table public.recipes add column details jsonb not null default '{}';
alter table public.recipes add constraint recipe_details_size check(pg_column_size(details)<=262144);
create index recipes_published_created_idx on public.recipes(created_at desc) where published;
grant select,insert,update,delete on public.recipes,public.recipe_ingredients to authenticated;
grant select on public.profiles to authenticated;
notify pgrst,'reload schema';
