SELECT 'CREATE DATABASE encoredrop_payment'
WHERE NOT EXISTS (SELECT FROM pg_database WHERE datname = 'encoredrop_payment')\gexec