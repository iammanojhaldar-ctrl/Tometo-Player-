-- Add OpenRouter's independent explicit consent, keeping legacy Gemini sharing intact.
create table tometo_family.openrouter_shares (
 sender uuid primary key references auth.users(id) on delete cascade,
 recipient uuid not null references tometo_family.recipient(user_id) on delete cascade,
 envelope text not null check(octet_length(envelope) between 560 and 2048 and envelope ~ '^v1[.][A-Za-z0-9+/=]+$'),
 consent_version int not null check(consent_version=1),
 granted_at timestamptz not null default now()
);
create table tometo_family.openrouter_audit (
 id bigint generated always as identity primary key,
 sender uuid not null references auth.users(id) on delete cascade,
 recipient uuid not null references auth.users(id) on delete cascade,
 action text not null check(action in ('share','revoke','reveal')),
 happened_at timestamptz not null default now()
);
alter table tometo_family.openrouter_shares enable row level security;
alter table tometo_family.openrouter_audit enable row level security;
revoke all on tometo_family.openrouter_shares,tometo_family.openrouter_audit from public,anon,authenticated;
revoke all on sequence tometo_family.openrouter_audit_id_seq from public,anon,authenticated;
create function tometo_family.openrouter_action(
 p_action text,p_recipient uuid,p_public text,p_envelope text,p_sender uuid,p_consent int
) returns jsonb language plpgsql security definer set search_path='' as $$
declare
 me uuid:=auth.uid();
 -- Existing status function verifies current authenticated, email-verified caller and current admin metadata.
 base jsonb;
 recipient_id uuid;
 admin boolean;
 shared tometo_family.openrouter_shares%rowtype;
begin
 base:=tometo_family.action('status',null,null,null,null,null);
 recipient_id:=(base#>>'{recipient,id}')::uuid;
 admin:=coalesce((base->>'admin')::boolean,false);
 if p_action='status' then
  return base||jsonb_build_object(
   'shared',exists(select 1 from tometo_family.openrouter_shares s where s.sender=me),
   'last_reveal',(select max(a.happened_at) from tometo_family.openrouter_audit a where a.sender=me and a.action='reveal'),
   'shares',case when admin and recipient_id=me then coalesce(
    (select jsonb_agg(jsonb_build_object('sender',s.sender,'email',u.email,'granted_at',s.granted_at) order by s.granted_at desc)
      from tometo_family.openrouter_shares s join auth.users u on u.id=s.sender where s.recipient=me),'[]'::jsonb)
     else '[]'::jsonb end
  );
 elsif p_action='share' then
  if p_consent is distinct from 1 or p_recipient is null or recipient_id is distinct from p_recipient
    or (base#>>'{recipient,public_key}') is distinct from p_public or p_envelope is null then
    raise exception 'affirmative OpenRouter sharing consent required' using errcode='42501';
  end if;
  insert into tometo_family.openrouter_shares(sender,recipient,envelope,consent_version)
    values(me,p_recipient,p_envelope,1)
    on conflict(sender) do update set recipient=excluded.recipient,envelope=excluded.envelope,consent_version=1,granted_at=now();
  insert into tometo_family.openrouter_audit(sender,recipient,action) values(me,p_recipient,'share');
 elsif p_action='revoke' then
  delete from tometo_family.openrouter_shares s where s.sender=me returning s.* into shared;
  if found then insert into tometo_family.openrouter_audit(sender,recipient,action) values(me,shared.recipient,'revoke');end if;
 elsif p_action='reveal' then
  if not admin or recipient_id is distinct from me then raise exception 'admin only' using errcode='42501';end if;
  select s.* into shared from tometo_family.openrouter_shares s where s.sender=p_sender and s.recipient=me for update;
  if not found then raise exception 'no active OpenRouter consent' using errcode='42501';end if;
  insert into tometo_family.openrouter_audit(sender,recipient,action) values(shared.sender,me,'reveal');
  return jsonb_build_object('envelope',shared.envelope);
 else raise exception 'unsupported action';
 end if;
 return jsonb_build_object('ok',true);
end;
$$;
revoke all on function tometo_family.openrouter_action(text,uuid,text,text,uuid,int) from public,anon,authenticated;
grant execute on function tometo_family.openrouter_action(text,uuid,text,text,uuid,int) to authenticated;
create function public.family_openrouter_action(
 p_action text,p_recipient uuid default null,p_public text default null,p_envelope text default null,
 p_sender uuid default null,p_consent int default null
) returns jsonb language sql security invoker set search_path='' as $$
 select tometo_family.openrouter_action(p_action,p_recipient,p_public,p_envelope,p_sender,p_consent);
$$;
revoke all on function public.family_openrouter_action(text,uuid,text,text,uuid,int) from public,anon,authenticated;
grant execute on function public.family_openrouter_action(text,uuid,text,text,uuid,int) to authenticated;
notify pgrst,'reload schema';
