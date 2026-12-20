create table public.youtube_sync (
 user_id uuid primary key default auth.uid() references auth.users(id) on delete cascade,
 revision bigint not null default 1 check (revision > 0),
 library jsonb not null default '{}' check (jsonb_typeof(library)='object' and octet_length(library::text)<=1048576 and coalesce(jsonb_array_length(library->'history'),0)<=200)
);
create table public.key_backups (
 user_id uuid primary key default auth.uid() references auth.users(id) on delete cascade,
 sealed_key text not null check (sealed_key ~ '^v1[.][A-Za-z0-9+/=]{60,4096}$')
);
alter table public.youtube_sync enable row level security;
alter table public.key_backups enable row level security;
revoke all on public.youtube_sync, public.key_backups from public,anon,authenticated;
grant select,insert,update,delete on public.youtube_sync, public.key_backups to authenticated;
create policy own_music on public.youtube_sync for all to authenticated using ((select auth.uid())=user_id) with check ((select auth.uid())=user_id);
create policy own_keys on public.key_backups for all to authenticated using ((select auth.uid())=user_id) with check ((select auth.uid())=user_id);
