-- Run only when no admin device is registered. Synthetic identities and dummy ciphertext are rolled back.
do $test$
declare
  a uuid:=gen_random_uuid();
  u uuid:=gen_random_uuid();
  v uuid:=gen_random_uuid();
  pub text:=repeat('A',560);
  env text:='v1.'||repeat('A',600);
begin
  begin
    if exists(select 1 from tometo_family.recipient) then raise exception 'test needs blank registration'; end if;
    insert into auth.users(id,email,email_confirmed_at,role,aud,raw_app_meta_data,created_at,updated_at)
    values (a,'test-admin-'||a||'@example.invalid',now(),'authenticated','authenticated','{"role":"super_admin","is_admin":true}',now(),now()),
           (u,'test-donor-'||u||'@example.invalid',now(),'authenticated','authenticated','{}',now(),now()),
           (v,'test-other-'||v||'@example.invalid',now(),'authenticated','authenticated','{}',now(),now());
    perform set_config('request.jwt.claim.sub',u::text,true);
    begin
      perform public.family_key_action('register',p_public=>pub);
      raise exception 'normal user registration unexpectedly allowed';
    exception when insufficient_privilege then null; end;
    perform set_config('request.jwt.claim.sub',a::text,true);
    if not (public.family_key_action('status')->>'admin')::boolean then raise exception 'admin role missing'; end if;
    perform public.family_key_action('register',p_public=>pub);
    perform set_config('request.jwt.claim.sub',u::text,true);
    begin
      perform public.family_key_action('share',a,pub,env,null,null);
      raise exception 'consentless sharing unexpectedly allowed';
    exception when insufficient_privilege then null; end;
    perform public.family_key_action('share',a,pub,env,null,1);
    if not (public.family_key_action('status')->>'shared')::boolean then raise exception 'share absent'; end if;
    perform set_config('request.jwt.claim.sub',v::text,true);
    begin
      perform public.family_key_action('reveal',p_sender=>u);
      raise exception 'normal user reveal unexpectedly allowed';
    exception when insufficient_privilege then null; end;
    perform set_config('request.jwt.claim.sub',a::text,true);
    if public.family_key_action('reveal',p_sender=>u)->>'envelope' is distinct from env then raise exception 'reveal failed'; end if;
    if (select count(*) from tometo_family.audit where sender=u and action='reveal')<>1 then raise exception 'audit missing'; end if;
    perform set_config('request.jwt.claim.sub',u::text,true);
    perform public.family_key_action('revoke');
    perform set_config('request.jwt.claim.sub',a::text,true);
    begin
      perform public.family_key_action('reveal',p_sender=>u);
      raise exception 'revoked key reveal unexpectedly allowed';
    exception when insufficient_privilege then null; end;
    raise exception using errcode='ZX001',message='rollback successful synthetic test';
  exception when sqlstate 'ZX001' then null;
  end;
end $test$;
