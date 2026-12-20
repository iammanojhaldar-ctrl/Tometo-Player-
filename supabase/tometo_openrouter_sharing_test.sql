-- Run only with no existing admin device registration. All synthetic test data rolls back.
do $test$
declare
 a uuid:=gen_random_uuid();
 u uuid:=gen_random_uuid();
 b uuid:=gen_random_uuid();
 p text:=repeat('A',560);
 e text:='v1.'||repeat('B',600);
begin
 begin
  if exists(select 1 from tometo_family.recipient) then raise exception 'test requires empty registration';end if;
  insert into auth.users(id,email,email_confirmed_at,role,aud,raw_app_meta_data,created_at,updated_at)
  values(a,'test-admin-'||a||'@example.invalid',now(),'authenticated','authenticated','{"role":"super_admin","is_admin":true}',now(),now()),
   (u,'test-donor-'||u||'@example.invalid',now(),'authenticated','authenticated','{}',now(),now()),
   (b,'test-other-'||b||'@example.invalid',now(),'authenticated','authenticated','{}',now(),now());
  perform set_config('request.jwt.claim.sub',a::text,true);
  perform public.family_key_action('register',p_public=>p);
  perform set_config('request.jwt.claim.sub',u::text,true);
  perform public.family_key_action('share',a,p,e,null,1);
  begin
    perform public.family_openrouter_action('share',a,p,e,null,null);
    raise exception 'consent missing was accepted';
  exception when insufficient_privilege then null;end;
  perform public.family_openrouter_action('share',a,p,e,null,1);
  if not (public.family_openrouter_action('status')->>'shared')::boolean then raise exception 'OpenRouter share absent';end if;
  perform set_config('request.jwt.claim.sub',b::text,true);
  begin
   perform public.family_openrouter_action('reveal',p_sender=>u);
   raise exception 'ordinary user reveal allowed';
  exception when insufficient_privilege then null;end;
  perform set_config('request.jwt.claim.sub',a::text,true);
  if public.family_openrouter_action('reveal',p_sender=>u)->>'envelope' is distinct from e then raise exception 'reveal failed';end if;
  if (select count(*) from tometo_family.openrouter_audit where sender=u and action='reveal')<>1 then raise exception 'reveal audit absent';end if;
  perform set_config('request.jwt.claim.sub',u::text,true);
  perform public.family_openrouter_action('revoke');
  if not (public.family_key_action('status')->>'shared')::boolean then raise exception 'Gemini sharing was affected';end if;
  perform set_config('request.jwt.claim.sub',a::text,true);
  begin
   perform public.family_openrouter_action('reveal',p_sender=>u);
   raise exception 'revoked OpenRouter key reveal allowed';
  exception when insufficient_privilege then null;end;
  raise exception using errcode='ZX001',message='rollback successful synthetic tests';
 exception when sqlstate 'ZX001' then null;
 end;
end $test$;