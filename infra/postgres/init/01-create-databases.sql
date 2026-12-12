-- Database-per-service: each microservice owns its schema exclusively.
-- No service ever queries another service's tables directly.
CREATE DATABASE encoredrop_auth;
CREATE DATABASE encoredrop_inventory;
CREATE DATABASE encoredrop_order;

-- enable UUID generation used by gen_random_uuid() in migrations
\c encoredrop_auth
CREATE EXTENSION IF NOT EXISTS pgcrypto;
\c encoredrop_inventory
CREATE EXTENSION IF NOT EXISTS pgcrypto;
\c encoredrop_order
CREATE EXTENSION IF NOT EXISTS pgcrypto;
