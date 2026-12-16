-- Item ids are read from the items themselves, and /search item finds them in the item logs, so nothing reads this
-- table. Most of its rows were items that only scrolled past in a voting crate's spin.
DROP TABLE IF EXISTS uuiditems;
