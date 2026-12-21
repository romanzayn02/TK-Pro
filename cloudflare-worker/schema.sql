CREATE TABLE IF NOT EXISTS users (
  id TEXT PRIMARY KEY,
  email TEXT NOT NULL UNIQUE,
  display_name TEXT NOT NULL,
  phone_normalized TEXT NOT NULL DEFAULT '',
  business_name TEXT NOT NULL DEFAULT '',
  currency_symbol TEXT NOT NULL DEFAULT '৳',
  created_at INTEGER NOT NULL,
  updated_at INTEGER NOT NULL
);
CREATE INDEX IF NOT EXISTS idx_users_phone ON users(phone_normalized);

CREATE TABLE IF NOT EXISTS shared_ledgers (
  id TEXT PRIMARY KEY,
  owner_user_id TEXT NOT NULL,
  owner_customer_uuid TEXT NOT NULL,
  owner_display_name TEXT NOT NULL,
  owner_phone TEXT NOT NULL DEFAULT '',
  party_name TEXT NOT NULL,
  party_phone_normalized TEXT NOT NULL DEFAULT '',
  party_type TEXT NOT NULL DEFAULT 'CUSTOMER',
  party_address TEXT NOT NULL DEFAULT '',
  party_user_id TEXT,
  party_customer_uuid TEXT,
  status TEXT NOT NULL DEFAULT 'WEB_ONLY',
  invite_code TEXT NOT NULL UNIQUE,
  view_token TEXT NOT NULL UNIQUE,
  currency_symbol TEXT NOT NULL DEFAULT '৳',
  created_at INTEGER NOT NULL,
  updated_at INTEGER NOT NULL
);
CREATE UNIQUE INDEX IF NOT EXISTS idx_ledgers_owner_cust ON shared_ledgers(owner_user_id, owner_customer_uuid);
CREATE INDEX IF NOT EXISTS idx_ledgers_party_user ON shared_ledgers(party_user_id);
CREATE INDEX IF NOT EXISTS idx_ledgers_party_phone ON shared_ledgers(party_phone_normalized);
CREATE INDEX IF NOT EXISTS idx_ledgers_invite ON shared_ledgers(invite_code);
CREATE INDEX IF NOT EXISTS idx_ledgers_view ON shared_ledgers(view_token);

CREATE TABLE IF NOT EXISTS shared_transactions (
  id TEXT PRIMARY KEY,
  ledger_id TEXT NOT NULL REFERENCES shared_ledgers(id) ON DELETE CASCADE,
  owner_perspective_type TEXT NOT NULL CHECK(owner_perspective_type IN ('DEBIT','CREDIT')),
  amount_paise INTEGER NOT NULL,
  category TEXT NOT NULL DEFAULT '',
  payment_method TEXT NOT NULL DEFAULT '',
  note TEXT NOT NULL DEFAULT '',
  tx_timestamp INTEGER NOT NULL,
  created_by_user_id TEXT NOT NULL,
  confirmation_status TEXT NOT NULL DEFAULT 'CONFIRMED',
  confirmed_by_user_id TEXT,
  confirmed_at INTEGER,
  is_deleted INTEGER NOT NULL DEFAULT 0,
  updated_at INTEGER NOT NULL
);
CREATE INDEX IF NOT EXISTS idx_tx_ledger_updated ON shared_transactions(ledger_id, updated_at);

CREATE TABLE IF NOT EXISTS web_login_codes (
  code_hash TEXT PRIMARY KEY,
  user_id TEXT NOT NULL,
  expires_at INTEGER NOT NULL,
  used INTEGER NOT NULL DEFAULT 0,
  created_at INTEGER NOT NULL
);
CREATE INDEX IF NOT EXISTS idx_web_codes_expires ON web_login_codes(expires_at);
