-- Every login token carries this number. Raising it ends all earlier logins of the account at once.
ALTER TABLE users ADD COLUMN token_version INTEGER NOT NULL DEFAULT 0;
