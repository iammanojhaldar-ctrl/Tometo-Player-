-- Opt-in family key sharing, independent of private key_backups.
-- Only encrypted envelopes are stored; the registered admin device owns the private key.
create schema tometo_family;
revoke all on schema tometo_family from public, anon, authenticated;
grant usage on schema tometo_family to authenticated;
create table tometo_family.recipient (
  singleton boolean primary key default true check (singleton),
  user_id uuid unique not null references auth.users(id) on delete cascade,
  public_key text not null check (octet_length(public_key) between 400 and 1000 and public_key ~ '^[A-Za-z0-9+/=]+$')
);
create table tometo_family.shares (
  sender uuid primary key references auth.users(id) on delete cascade,
  recipient uuid not null references tometo_family.recipient(user_id) on delete cascade,
  envelope text not null check (octet_length(envelope) between 560 and 2048 and envelope ~ '^v1[.][A-Za-z0-9+/=]+$'),
  consent_version int not null check (consent_version=1),
  granted_at timestamptz not null default now()
);
create table tometo_family.audit (
  id bigint generated always as identity primary key,
  sender uuid not null references auth.users(id) on delete cascade,
  recipient uuid not null references auth.users(id) on delete cascade,
  action text not null check (action in ('share','revoke','reveal')),
  happened_at timestamptz not null default now()
);
alter table tometo_family.recipient enable row level security;
alter table tometo_family.shares enable row level security;
alter table tometo_family.audit enable row level security;
revoke all on all tables in schema tometo_family from public, anon, authenticated;
revoke all on all sequences in schema tometo_family from public, anon, authenticated;
create function tometo_family.action(
  p_action text, p_recipient uuid, p_public text, p_envelope text, p_sender uuid, p_consent int
) returns jsonb language plpgsql security definer set search_path='' as $$
declare
  me uuid := auth.uid();
  admin boolean;
  registered tometo_family.recipient%rowtype;
  shared tometo_family.shares%rowtype;
  result jsonb;
begin
  if me is null or not exists (select 1 from auth.users u where u.id=me and u.email_confirmed_at is not null) then
    raise exception 'verified sign-in required' using errcode='42501';
  end if;
  select coalesce(u.raw_app_meta_data->>'role'='super_admin' and u.raw_app_meta_data->>'is_admin'='true',false)
    into admin from auth.users u where u.id=me;
  select r.* into registered from tometo_family.recipient r join auth.users u on u.id=r.user_id
   where u.raw_app_meta_data->>'role'='super_admin' and u.raw_app_meta_data->>'is_admin'='true'
     and u.email_confirmed_at is not null;
  if p_action='status' then
    select jsonb_build_object(
      'admin',admin,
      'recipient',case when registered.user_id is null then null else jsonb_build_object(
        'id',registered.user_id,'public_key',registered.public_key,
        'label',(select left(u.email,2)||'***@'||split_part(u.email,'@',2) from auth.users u where u.id=registered.user_id)) end,
      'shared',exists(select 1 from tometo_family.shares s where s.sender=me),
      'last_reveal',(select max(a.happened_at) from tometo_family.audit a where a.sender=me and a.action='reveal'),
      'shares',case when admin and registered.user_id=me then
        coalesce((select jsonb_agg(jsonb_build_object('sender',s.sender,'email',u.email,'granted_at',s.granted_at)
          order by s.granted_at desc) from tometo_family.shares s join auth.users u on u.id=s.sender where s.recipient=me),'[]'::jsonb)
        else '[]'::jsonb end
    ) into result;
    return result;
  elsif p_action='register' then
    if not admin then raise exception 'admin only' using errcode='42501'; end if;
    if p_public is null then raise exception 'public key required'; end if;
    insert into tometo_family.recipient(singleton,user_id,public_key) values(true,me,p_public)
      on conflict (singleton) do nothing;
    if not exists(select 1 from tometo_family.recipient r where r.user_id=me and r.public_key=p_public) then
      raise exception 'recipient already registered on another device' using errcode='42501';
    end if;
  elsif p_action='share' then
    if p_consent is distinct from 1 or p_recipient is null or registered.user_id is distinct from p_recipient
       or registered.public_key is distinct from p_public or p_envelope is null then
      raise exception 'affirmative sharing consent and current recipient required' using errcode='42501';
    end if;
    insert into tometo_family.shares(sender,recipient,envelope,consent_version)
      values(me,p_recipient,p_envelope,1)
      on conflict(sender) do update set recipient=excluded.recipient,envelope=excluded.envelope,
        consent_version=1,granted_at=now();
    insert into tometo_family.audit(sender,recipient,action) values(me,p_recipient,'share');
  elsif p_action='revoke' then
    delete from tometo_family.shares s where s.sender=me returning s.* into shared;
    if found then insert into tometo_family.audit(sender,recipient,action) values(me,shared.recipient,'revoke'); end if;
  elsif p_action='reveal' then
    if not admin or registered.user_id is distinct from me then raise exception 'admin only' using errcode='42501'; end if;
    select s.* into shared from tometo_family.shares s where s.sender=p_sender and s.recipient=me for update;
    if not found then raise exception 'no active consent' using errcode='42501'; end if;
    insert into tometo_family.audit(sender,recipient,action) values(shared.sender,me,'reveal');
    return jsonb_build_object('envelope',shared.envelope);
  else
    raise exception 'unsupported action';
  end if;
  return jsonb_build_object('ok',true);
end;
$$;
revoke all on function tometo_family.action(text,uuid,text,text,uuid,int) from public,anon,authenticated;
grant execute on function tometo_family.action(text,uuid,text,text,uuid,int) to authenticated;
create function public.family_key_action(
  p_action text, p_recipient uuid default null, p_public text default null,
  p_envelope text default null, p_sender uuid default null, p_consent int default null
) returns jsonb language sql security invoker set search_path='' as $$
  select tometo_family.action(p_action,p_recipient,p_public,p_envelope,p_sender,p_consent);
$$;
revoke all on function public.family_key_action(text,uuid,text,text,uuid,int) from public,anon,authenticated;
grant execute on function public.family_key_action(text,uuid,text,text,uuid,int) to authenticated;
notify pgrst, 'reload schema';
