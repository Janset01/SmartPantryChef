-- Qualify the mutation block variable explicitly; prevent duplicate transfer IDs.
create or replace function private.kitchen_action(action text, kid uuid, expected_revision bigint, operation_id uuid, payload jsonb)
returns jsonb language plpgsql security definer set search_path='' as $$
<<mutation>>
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
  if exists(select 1 from jsonb_array_elements(state->'stock') e where e->>'id'=item->>'id') then raise exception 'Bu ürün zaten stokta. Yenileyin.'; end if;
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
 update public.kitchens set state=mutation.state,revision=revision+1,updated_at=now() where id=kid;
 insert into public.kitchen_operations values(kid,operation_id,uid,left(coalesce(payload->>'description',action),200),now());
 return private.kitchen_snapshot(kid);
end $$;

-- A published document must remain decodable by every client, even if written through REST.
create function private.valid_recipe_details(value jsonb) returns boolean
language plpgsql immutable security invoker set search_path='' as $$
declare ingredient jsonb; field text;
begin
 if jsonb_typeof(value) is distinct from 'object' then return false; end if;
 foreach field in array array['equipment','tips','difficulty'] loop
  if value ? field and jsonb_typeof(value->field) <> 'string' then return false; end if;
 end loop;
 foreach field in array array['prepMinutes','cookMinutes'] loop
  if value ? field and value->field <> 'null'::jsonb then
   if jsonb_typeof(value->field) <> 'number' then return false; end if;
   if (value->>field)::numeric < 0 or (value->>field)::numeric > 100000 or trunc((value->>field)::numeric) <> (value->>field)::numeric then return false; end if;
  end if;
 end loop;
 if value ? 'ingredients' then
  if jsonb_typeof(value->'ingredients') <> 'array' then return false; end if;
  if jsonb_array_length(value->'ingredients')>200 then return false; end if;
  for ingredient in select * from jsonb_array_elements(value->'ingredients') loop
   if jsonb_typeof(ingredient->'name') is distinct from 'string' or coalesce(length(trim(ingredient->>'name')),0) not between 1 and 120 then return false; end if;
   if jsonb_typeof(ingredient->'unit') is distinct from 'string' or length(ingredient->>'unit')>80 then return false; end if;
   if ingredient ? 'groupName' and jsonb_typeof(ingredient->'groupName') <> 'string' then return false; end if;
   if jsonb_typeof(ingredient->'quantity') is distinct from 'number' then return false; end if;
   if not ((ingredient->>'quantity')::numeric>0 and (ingredient->>'quantity')::numeric<=1000000) then return false; end if;
  end loop;
 end if;
 return true;
end $$;
revoke all on function private.valid_recipe_details(jsonb) from public,anon;
grant execute on function private.valid_recipe_details(jsonb) to authenticated;
alter table public.recipes add constraint recipe_details_valid check(private.valid_recipe_details(details));
notify pgrst,'reload schema';
