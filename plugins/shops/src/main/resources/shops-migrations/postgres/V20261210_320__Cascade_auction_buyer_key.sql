-- Every other table keyed on a client deletes its rows with the client. This key didn't, so deleting a client who had
-- bought at auction failed. A key's delete rule can't be altered in place, so the key is dropped, whatever it was
-- named, and added again.
DO $$
DECLARE
    old_key TEXT;
BEGIN
    FOR old_key IN
        SELECT con.conname
        FROM pg_constraint AS con
                 JOIN pg_attribute AS att ON att.attrelid = con.conrelid AND att.attnum = ANY (con.conkey)
        WHERE con.conrelid = 'auction_transaction_history'::regclass
          AND con.contype = 'f'
          AND con.confrelid = 'clients'::regclass
          AND att.attname = 'buyer'
    LOOP
        EXECUTE format('ALTER TABLE auction_transaction_history DROP CONSTRAINT %I', old_key);
    END LOOP;
END
$$;

ALTER TABLE auction_transaction_history
    ADD CONSTRAINT auction_transaction_history_buyer_fkey
        FOREIGN KEY (buyer) REFERENCES clients (id) ON DELETE CASCADE;
