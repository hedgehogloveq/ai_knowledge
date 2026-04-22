-- Align Spring AI vector_store embedding dimension with the configured model.
-- Use this when existing environments were initialized with a different dimension.

ALTER TABLE IF EXISTS public.vector_store
    ALTER COLUMN embedding TYPE vector(1024);
