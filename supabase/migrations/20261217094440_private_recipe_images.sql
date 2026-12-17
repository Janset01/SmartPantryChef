insert into storage.buckets(id,name,public,file_size_limit,allowed_mime_types)
values('recipe-images','recipe-images',false,5242880,array['image/jpeg','image/png','image/webp']);
create policy recipe_image_upload on storage.objects for insert to authenticated
with check(bucket_id='recipe-images' and (storage.foldername(name))[1]=(select auth.uid())::text);
create policy recipe_image_update on storage.objects for update to authenticated
using(bucket_id='recipe-images' and (storage.foldername(name))[1]=(select auth.uid())::text)
with check(bucket_id='recipe-images' and (storage.foldername(name))[1]=(select auth.uid())::text);
create policy recipe_image_delete on storage.objects for delete to authenticated
using(bucket_id='recipe-images' and (storage.foldername(name))[1]=(select auth.uid())::text);
create policy recipe_image_read on storage.objects for select to authenticated
using(bucket_id='recipe-images' and (
 (storage.foldername(name))[1]=(select auth.uid())::text or
 exists(select 1 from public.recipes r where r.published and r.image_url=storage.objects.name and r.user_id::text=(storage.foldername(storage.objects.name))[1])
));
create index recipes_image_path_idx on public.recipes(image_url) where image_url is not null;
alter table public.recipes add constraint recipe_image_owned_path check(image_url is null or image_url like user_id::text||'/%');
-- Intentional deny-all; invite secrets are accessible only through the checked RPC.
create policy no_direct_invite_access on public.kitchen_invites for all to authenticated using(false) with check(false);
notify pgrst,'reload schema';
