-- PostgreSQL bounds repetitions at 255. Check the length separately from the alphabet.
alter table public.key_backups
  drop constraint key_backups_sealed_key_check,
  add constraint key_backups_sealed_key_check check (
    octet_length(sealed_key) between 63 and 4099
    and sealed_key ~ '^v1[.][A-Za-z0-9+/=]+$'
  );
