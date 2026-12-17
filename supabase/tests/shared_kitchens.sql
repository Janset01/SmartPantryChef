-- Run against a migrated test/staging database; all fixture data is rolled back.
begin;
select set_config('test.owner',gen_random_uuid()::text,true),
       set_config('test.editor',gen_random_uuid()::text,true),
       set_config('test.outsider',gen_random_uuid()::text,true),
       set_config('test.kitchen',gen_random_uuid()::text,true);
insert into auth.users(id,email,raw_user_meta_data)
 select current_setting('test.'||role)::uuid,role||'-'||gen_random_uuid()||'@example.invalid',jsonb_build_object('display_name',role)
 from unnest(array['owner','editor','outsider']) role;
set local role authenticated;
do $$
declare owner_id uuid:=current_setting('test.owner')::uuid;
 editor_id uuid:=current_setting('test.editor')::uuid;
 outsider_id uuid:=current_setting('test.outsider')::uuid;
 kid uuid:=current_setting('test.kitchen')::uuid;
 result jsonb; invite text; denied boolean; op uuid:=gen_random_uuid(); rid uuid:=gen_random_uuid();
begin
 perform set_config('request.jwt.claim.sub',owner_id::text,true);
 result:=public.kitchen_action('create',kid,0,gen_random_uuid(),'{"name":"Integration kitchen"}');
 assert result->>'owner_id'=owner_id::text,'owner must be recorded';
 result:=public.kitchen_action('invite',kid,0,gen_random_uuid(),'{}'); invite:=result->>'token';
 perform set_config('request.jwt.claim.sub',outsider_id::text,true);
 assert (select count(*) from public.kitchens where id=kid)=0,'outsider RLS must hide kitchen';
 denied:=false;
 begin perform public.kitchen_snapshot(kid); exception when insufficient_privilege then denied:=true; end;
 assert denied,'outsider snapshot must be denied';
 perform set_config('request.jwt.claim.sub',editor_id::text,true);
 perform public.kitchen_action('join',kid,0,gen_random_uuid(),jsonb_build_object('token',invite));
 assert (select count(*) from public.kitchens where id=kid)=1,'joined member must read kitchen';
 denied:=false;
 begin perform public.kitchen_action('invite',kid,0,gen_random_uuid(),'{}'); exception when insufficient_privilege then denied:=true; end;
 assert denied,'editor must not invite';
 denied:=false;
 begin perform public.kitchen_action('remove_member',kid,0,gen_random_uuid(),jsonb_build_object('user_id',owner_id)); exception when insufficient_privilege then denied:=true; end;
 assert denied,'editor must not remove owner';
 perform public.kitchen_action('put_stock',kid,0,gen_random_uuid(),'{"item":{"id":"rice","name":"Rice","quantity":500,"unit":"g"}}');
 perform public.kitchen_action('put_plan',kid,1,gen_random_uuid(),'{"item":{"id":"lunch","name":"Lunch","date":"2026-12-17"}}');
 result:=public.kitchen_action('cook',kid,2,op,'{"id":"lunch","uses":[{"id":"rice","quantity":100}]}');
 assert (result#>>'{state,stock,0,quantity}')::numeric=400,'cook must deduct stock';
 result:=public.kitchen_action('cook',kid,2,op,'{"id":"lunch","uses":[{"id":"rice","quantity":100}]}');
 assert (result#>>'{state,stock,0,quantity}')::numeric=400,'same operation must not deduct twice';
 assert (result->>'revision')::int=3,'replay must not increment revision';
 denied:=false;
 begin perform public.kitchen_action('put_stock',kid,2,gen_random_uuid(),'{"item":{"id":"rice","name":"Rice","quantity":999,"unit":"g"}}'); exception when serialization_failure then denied:=true; end;
 assert denied,'stale client must not overwrite newer stock';
 perform public.kitchen_action('put_plan',kid,3,gen_random_uuid(),'{"item":{"id":"dinner","name":"Dinner","date":"2026-12-17"}}');
 denied:=false;
 begin perform public.kitchen_action('cook',kid,4,gen_random_uuid(),'{"id":"dinner","uses":[{"id":"rice","quantity":450}]}'); exception when raise_exception then denied:=true; end;
 assert denied,'insufficient stock must reject whole transaction';
 result:=public.kitchen_snapshot(kid);
 assert (result->>'revision')::int=4 and (result#>>'{state,stock,0,quantity}')::numeric=400,'failed cooking must leave stock and version unchanged';
 perform public.kitchen_action('put_shopping',kid,4,gen_random_uuid(),'{"item":{"id":"milk","name":"Milk","quantity":1,"unit":"l"}}');
 result:=public.kitchen_action('purchase',kid,5,gen_random_uuid(),'{"id":"milk","location":"Buzdolabı","expiry":"2026-12-20"}');
 assert jsonb_array_length(result#>'{state,shopping}')=0 and jsonb_array_length(result#>'{state,stock}')=2,'purchase must transfer atomically';
 denied:=false;
 begin update public.kitchens set revision=999 where id=kid; exception when insufficient_privilege then denied:=true; end;
 assert denied,'direct table mutation must be denied';
 perform set_config('request.jwt.claim.sub',outsider_id::text,true);
 denied:=false;
 begin perform public.kitchen_action('join',kid,0,gen_random_uuid(),jsonb_build_object('token',invite)); exception when raise_exception then denied:=true; end;
 assert denied,'invite must be single use';
 perform set_config('request.jwt.claim.sub',owner_id::text,true);
 perform public.kitchen_action('remove_member',kid,6,gen_random_uuid(),jsonb_build_object('user_id',editor_id));
 perform set_config('request.jwt.claim.sub',editor_id::text,true);
 denied:=false;
 begin perform public.kitchen_snapshot(kid); exception when insufficient_privilege then denied:=true; end;
 assert denied,'removed member must lose access';
 denied:=false;
 begin perform public.kitchen_action('join',kid,0,gen_random_uuid(),jsonb_build_object('token',invite)); exception when raise_exception then denied:=true; end;
 assert denied,'removed member must not reuse consumed invitation';
 perform set_config('request.jwt.claim.sub',owner_id::text,true);
 insert into public.recipes(id,user_id,name,category,preparation_time,servings,ingredients,instructions,published)
 values(rid,owner_id,'Shared soup','Soup','10 min','2','Water','Boil',false);
 perform set_config('request.jwt.claim.sub',outsider_id::text,true);
 assert (select count(*) from public.recipes where id=rid)=0,'draft must be private';
 perform set_config('request.jwt.claim.sub',owner_id::text,true);
 update public.recipes set published=true where id=rid;
 perform set_config('request.jwt.claim.sub',outsider_id::text,true);
 assert (select count(*) from public.recipes where id=rid)=1,'published recipe must be visible';
 update public.recipes set name='stolen' where id=rid;
 assert (select name from public.recipes where id=rid)='Shared soup','another member cannot edit recipe';
 perform set_config('request.jwt.claim.sub',owner_id::text,true);
 update public.recipes set published=false where id=rid;
 perform set_config('request.jwt.claim.sub',outsider_id::text,true);
 assert (select count(*) from public.recipes where id=rid)=0,'unpublished recipe must disappear';
end $$;
rollback;
select 'shared kitchens and recipe access assertions passed; fixtures rolled back' as result;
