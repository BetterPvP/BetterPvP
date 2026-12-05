-- Game owns champions_hotbar_layouts: its HotBarLayoutManager is the only code that reads or writes it, and its jOOQ
-- class lives here. champions-migrations V20251108_1 creates the same table with IF NOT EXISTS and hides it from jOOQ,
-- so wherever both run, whichever comes second does nothing. That shipped migration stays as it is; changes to the
-- table go in game's migrations.
COMMENT ON TABLE champions_hotbar_layouts IS 'Owned by the game module: change it in game-migrations.';
