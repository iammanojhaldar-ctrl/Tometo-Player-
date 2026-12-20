-- Keep the previous payload guard and add a stricter history cap.
alter table public.youtube_sync add constraint youtube_history_50
  check (coalesce(jsonb_array_length(library->'history'),0) <= 50);
