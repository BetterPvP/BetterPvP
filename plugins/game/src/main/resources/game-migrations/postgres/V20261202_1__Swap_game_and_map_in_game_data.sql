-- GameInfo used to take the map name first while every caller passed the game first, so each row
-- in game_data holds the map under game and the game under map (CLANS-247). Postgres reads the old
-- values on the right of SET, so this swaps them in one statement.
UPDATE game_data SET game = map, map = game;
