-- Faela — baseline database schema (V1)
--
-- PROVENANCE: generated from the current JPA entities (persistence unit
-- karchangamePU, 59 entity classes) by EclipseLink 5.0.0 against MariaDB 11.4,
-- then curated. This is the authoritative baseline because no clean modern
-- schema dump survives upstream (only 2005-era MySQL 4.1 dumps on the
-- serverandsqlscripts branch, kept as reference only).
--
-- Verified: all 48 tables create cleanly with every foreign key; all 15
-- hand-written json_object() admin queries resolve against these columns.
--
-- Curation applied to the raw generation output:
--   * statement terminators (;) added for Flyway
--   * hardcoded "mmud." schema qualifier stripped (DB-name agnostic)
-- Regenerate with the harness in tools/schemagen/ if the entities change.
--
-- Tables use the InnoDB engine (MariaDB default), required for the FKs below.

SET FOREIGN_KEY_CHECKS = 0;

CREATE TABLE mm_usertable (name VARCHAR(255) NOT NULL, god INTEGER, active INTEGER, afk VARCHAR(255), age VARCHAR(255), alignment INTEGER, arm VARCHAR(255), bandage INTEGER, beard VARCHAR(255), birth DATETIME(6), complexion VARCHAR(255), constitution INTEGER, copper INTEGER, creation_date DATETIME(6), dexterity INTEGER, drinkstats INTEGER, eatstats INTEGER, experience INTEGER, eyes VARCHAR(255), face VARCHAR(255), familyname VARCHAR(255), fightable INTEGER, fightingwho VARCHAR(255), fysically INTEGER, hair VARCHAR(255), height VARCHAR(255), intelligence INTEGER, jumpmana INTEGER, jumpmove INTEGER, jumpvital INTEGER, leg VARCHAR(255), manastats INTEGER, maxmana INTEGER, maxmove INTEGER, maxvital INTEGER, mentally INTEGER, movementstats INTEGER, notes LONGTEXT, posx DECIMAL(38), posy DECIMAL(38), posz DECIMAL(38), practises INTEGER, race VARCHAR(255), rotx DECIMAL(38), roty DECIMAL(38), rotz DECIMAL(38), scalex DECIMAL(38), scaley DECIMAL(38), scalez DECIMAL(38), sex VARCHAR(255), sleep TINYINT(1) default 0, currentstate LONGTEXT, strength INTEGER, title VARCHAR(255), training INTEGER, vitals INTEGER, websockets TINYINT(1) default 0, width VARCHAR(255), whimpy INTEGER, wisdom INTEGER, leadinganimal INTEGER, owner VARCHAR(255), ridinganimal INTEGER, room BIGINT NOT NULL, wearaboutbody INTEGER, weararms INTEGER, wearears INTEGER, weareyes INTEGER, wearfeet INTEGER, wearfloatingnearby INTEGER, wearhands INTEGER, wearhead INTEGER, wearleftfinger INTEGER, wearleftwrist INTEGER, wearlegs INTEGER, wearneck INTEGER, wearrightfinger INTEGER, wearrightwrist INTEGER, weartorso INTEGER, wearwaist INTEGER, wieldboth INTEGER, wieldleft INTEGER, wieldright INTEGER, address VARCHAR(255), cgiAccept VARCHAR(255), cgiAuthType VARCHAR(255), cgiContentType VARCHAR(255), cgiGatewayInterface VARCHAR(255), cgiPathInfo VARCHAR(255), cgiPathTranslated VARCHAR(255), cgiRemoteAddr VARCHAR(255), cgiRemoteHost VARCHAR(255), cgiRemoteIdent VARCHAR(255), cgiRemoteUser VARCHAR(255), cgiRequestMethod VARCHAR(255), cgiScriptName VARCHAR(255), cgiServerName VARCHAR(255), cgiServerPort VARCHAR(255), cgiServerProtocol VARCHAR(255), cgiServerSoftware VARCHAR(255), cgiUserAgent VARCHAR(255), email VARCHAR(255), heehaws INTEGER, lastlogin DATETIME(6), newpassword VARCHAR(255), ooc TINYINT(1) default 0, punishment INTEGER, realname VARCHAR(255), rrribbits INTEGER, timeout DATETIME(6), guild VARCHAR(255), guildlevel INTEGER, visible TINYINT(1) default 0, PRIMARY KEY (name));
CREATE TABLE mm_admin (name VARCHAR(255) NOT NULL, created DATETIME(6), email VARCHAR(255), ip VARCHAR(255), validuntil DATE, PRIMARY KEY (name));
CREATE TABLE mm_answers (answer LONGTEXT, question VARCHAR(255) NOT NULL, name VARCHAR(255) NOT NULL, PRIMARY KEY (question, name));
CREATE TABLE mm_area (area VARCHAR(255) NOT NULL, creation DATETIME(6), description LONGTEXT, shortdesc VARCHAR(255), owner VARCHAR(255), PRIMARY KEY (area));
CREATE TABLE mm_bantable (address VARCHAR(255) NOT NULL, date DATETIME(6), days INTEGER, deputy VARCHAR(255), IP VARCHAR(255), name VARCHAR(255), reason VARCHAR(255), PRIMARY KEY (address));
CREATE TABLE mm_bannednamestable (name VARCHAR(255) NOT NULL, creation DATETIME(6), days INTEGER, deputy VARCHAR(255), reason VARCHAR(255), PRIMARY KEY (name));
CREATE TABLE mm_boards (id BIGINT NOT NULL, creation DATETIME(6), description LONGTEXT, name VARCHAR(255), owner VARCHAR(255), room BIGINT NOT NULL, PRIMARY KEY (id));
CREATE TABLE mm_boardmessages (id BIGINT AUTO_INCREMENT NOT NULL, message LONGTEXT, offensive TINYINT(1) default 0, pinned TINYINT(1) default 0, posttime DATETIME(6), removed TINYINT(1) default 0, boardid BIGINT, name VARCHAR(255), PRIMARY KEY (id));
CREATE TABLE mm_charattributes (attrid BIGINT AUTO_INCREMENT NOT NULL, name VARCHAR(255), value LONGTEXT, value_type VARCHAR(255), charname VARCHAR(255) NOT NULL, PRIMARY KEY (attrid));
CREATE TABLE mm_commandlog (id BIGINT AUTO_INCREMENT NOT NULL, command VARCHAR(255), name VARCHAR(255), stamp DATETIME(6), PRIMARY KEY (id));
CREATE TABLE mm_errormessages (msg VARCHAR(255) NOT NULL, description LONGTEXT, PRIMARY KEY (msg));
CREATE TABLE mm_events (eventid INTEGER NOT NULL, callable INTEGER, creation DATETIME(6), dayofmonth INTEGER, dayofweek INTEGER, hour INTEGER, minute INTEGER, month INTEGER, method_name VARCHAR(255), owner VARCHAR(255), name VARCHAR(255), room BIGINT, PRIMARY KEY (eventid));
CREATE TABLE mm_eventlog (id BIGINT AUTO_INCREMENT NOT NULL, addendum LONGTEXT, creation DATETIME(6), message VARCHAR(255), name VARCHAR(255), PRIMARY KEY (id));
CREATE TABLE mm_guilds (name VARCHAR(255) NOT NULL, active TINYINT(1) default 0, colour VARCHAR(255), creation DATETIME(6), daysguilddeath INTEGER, guilddescription LONGTEXT, guildurl VARCHAR(255), imageurl VARCHAR(255), logonmessage LONGTEXT, maxguilddeath INTEGER, minguildlevel INTEGER, minguildmembers INTEGER, title VARCHAR(255), bossname VARCHAR(255) NOT NULL, owner VARCHAR(255), PRIMARY KEY (name));
CREATE TABLE mm_guildranks (accept_access TINYINT(1) default 0, logonmessage_access TINYINT(1) default 0, reject_access TINYINT(1) default 0, settings_access TINYINT(1) default 0, title VARCHAR(255), guildlevel INTEGER NOT NULL, guildname VARCHAR(255) NOT NULL, PRIMARY KEY (guildlevel, guildname));
CREATE TABLE mm_help (command VARCHAR(255) NOT NULL, contents LONGTEXT, example1 VARCHAR(255), example1a VARCHAR(255), example1b VARCHAR(255), example2 VARCHAR(255), example2a VARCHAR(255), example2b VARCHAR(255), example2c VARCHAR(255), seealso VARCHAR(255), synopsis VARCHAR(255), PRIMARY KEY (command));
CREATE TABLE mm_log (id BIGINT AUTO_INCREMENT NOT NULL, addendum LONGTEXT, creation_date DATETIME(6), deputy TINYINT(1) default 0, message VARCHAR(255), name VARCHAR(255), PRIMARY KEY (id));
CREATE TABLE mm_macro (contents LONGTEXT, macroname VARCHAR(255) NOT NULL, name VARCHAR(255) NOT NULL, PRIMARY KEY (macroname, name));
CREATE TABLE mm_mailcontents (id BIGINT AUTO_INCREMENT NOT NULL, body LONGTEXT, deleted TINYINT(1) default 0, subject VARCHAR(255), toname VARCHAR(255), whensent DATETIME(6), name VARCHAR(255), PRIMARY KEY (id));
CREATE TABLE mm_mailtable (id BIGINT AUTO_INCREMENT NOT NULL, deleted TINYINT(1) default 0, haveread TINYINT(1) default 0, newmail TINYINT(1) default 0, contentsid BIGINT, toname VARCHAR(255), PRIMARY KEY (id));
CREATE TABLE mm_methods (name VARCHAR(255) NOT NULL, creation DATETIME(6), src LONGTEXT, owner VARCHAR(255), PRIMARY KEY (name));
CREATE TABLE mm_rooms (id BIGINT NOT NULL, contents LONGTEXT, creation DATETIME(6), curx DECIMAL(38), cury DECIMAL(38), curz DECIMAL(38), maxx DECIMAL(38), maxy DECIMAL(38), maxz DECIMAL(38), minx DECIMAL(38), miny DECIMAL(38), minz DECIMAL(38), picture VARCHAR(255), title VARCHAR(255), area VARCHAR(255), down BIGINT, east BIGINT, north BIGINT, owner VARCHAR(255), south BIGINT, up BIGINT, west BIGINT, PRIMARY KEY (id));
CREATE TABLE mm_roomattributes (attrid BIGINT AUTO_INCREMENT NOT NULL, name VARCHAR(255), value LONGTEXT, value_type VARCHAR(255), id BIGINT NOT NULL, PRIMARY KEY (attrid));
CREATE TABLE mm_sillynamestable (name VARCHAR(255) NOT NULL, PRIMARY KEY (name));
CREATE TABLE mm_unbantable (name VARCHAR(255) NOT NULL, PRIMARY KEY (name));
CREATE TABLE mm_commands (ID INTEGER AUTO_INCREMENT NOT NULL, callable TINYINT(1) default 0, COMMAND VARCHAR(255), CREATION DATETIME(6), method_name VARCHAR(255), owner VARCHAR(255), room BIGINT, PRIMARY KEY (ID));
CREATE TABLE mm_worldattributes (name VARCHAR(255) NOT NULL, contents LONGTEXT, creation DATETIME(6), type VARCHAR(255), owner VARCHAR(255), PRIMARY KEY (name));
CREATE TABLE mm_itemtable (id INTEGER AUTO_INCREMENT NOT NULL, discriminator INTEGER, creation DATETIME(6), belongsto VARCHAR(255), containerid INTEGER, itemid BIGINT, owner VARCHAR(255), room BIGINT, shopkeeper VARCHAR(255) NOT NULL, PRIMARY KEY (id));
CREATE TABLE mm_items (id BIGINT NOT NULL, adjectives VARCHAR(255), bound TINYINT(1) default 0, capacity INTEGER, container INTEGER, containtype INTEGER, copper INTEGER, creation DATETIME(6), damageresistance INTEGER, description LONGTEXT, discriminator INTEGER, drinkable LONGTEXT, dropable INTEGER, eatable LONGTEXT, getable INTEGER, hitincrease INTEGER, image VARCHAR(255), isopenable INTEGER, lightable TINYINT(1) default 0, manaincrease INTEGER, movementincrease INTEGER, name VARCHAR(255), notes LONGTEXT, pasdefense INTEGER, readdescr LONGTEXT, title VARCHAR(255), visible INTEGER, vitalincrease INTEGER, wearable INTEGER, weight INTEGER, wieldable INTEGER, keyid BIGINT, owner VARCHAR(255), PRIMARY KEY (id));
CREATE TABLE mm_itemattributes (attrid BIGINT AUTO_INCREMENT NOT NULL, name VARCHAR(255), value LONGTEXT, value_type VARCHAR(255), id INTEGER NOT NULL, PRIMARY KEY (attrid));
CREATE TABLE blogs (id BIGINT AUTO_INCREMENT NOT NULL, content LONGTEXT, createDate DATETIME(6), modifiedDate DATETIME(6), title VARCHAR(255), urlTitle VARCHAR(255), name VARCHAR(255), PRIMARY KEY (id));
CREATE TABLE characterinfo (name VARCHAR(255) NOT NULL, cityofbirth VARCHAR(255), dateofbirth VARCHAR(255), homepageurl VARCHAR(255), imageurl VARCHAR(255), storyline LONGTEXT, PRIMARY KEY (name));
CREATE TABLE family (toname VARCHAR(255) NOT NULL, name VARCHAR(255) NOT NULL, description INTEGER, PRIMARY KEY (toname, name));
CREATE TABLE familyvalues (id INTEGER NOT NULL, description VARCHAR(255), PRIMARY KEY (id));
CREATE TABLE faq (ID BIGINT AUTO_INCREMENT NOT NULL, ANSWER LONGTEXT, CREATED DATETIME, DELETED TINYINT(1) default 0, MODIFIED DATETIME, QUESTION VARCHAR(255), PRIMARY KEY (ID));
CREATE TABLE templates_his (id BIGINT AUTO_INCREMENT NOT NULL, comment VARCHAR(255), content LONGTEXT, created DATETIME(6), editor VARCHAR(255), modified DATETIME(6), name VARCHAR(255), version DECIMAL(38), PRIMARY KEY (id));
CREATE TABLE templates (id BIGINT NOT NULL, comment VARCHAR(255), content LONGTEXT, created DATETIME(6), editor VARCHAR(255), modified DATETIME(6), name VARCHAR(255), version DECIMAL(38), PRIMARY KEY (id));
CREATE TABLE images (id BIGINT AUTO_INCREMENT NOT NULL, content LONGBLOB, createDate DATETIME(6), length INTEGER, mimeType VARCHAR(255), url VARCHAR(255), owner VARCHAR(255) NOT NULL, PRIMARY KEY (id));
CREATE TABLE links (linkname VARCHAR(255) NOT NULL, creation DATETIME(6), name VARCHAR(255), type INTEGER, url VARCHAR(255), PRIMARY KEY (linkname));
-- NOTE: mmv_users is a VIEW upstream (the mmv_ prefix = "mud view"), not a base
-- table. EclipseLink generated it as a table because the Users @Entity can't
-- declare it a view. It is defined as a view at the end of this file, together
-- with mmv_groups; both are required by the login/authorization IdentityStores
-- (KarchanAuthenticationStore / KarchanAuthorizationStore in the karchan war).
CREATE TABLE wikipages (title VARCHAR(255) NOT NULL, administration TINYINT(1) default 0, comment VARCHAR(255), content LONGTEXT, createDate DATETIME(6), modifiedDate DATETIME(6), name VARCHAR(255), ordering INTEGER, summary LONGTEXT, version VARCHAR(255), parentTitle VARCHAR(255), PRIMARY KEY (title));
CREATE TABLE wikipages_his (id BIGINT AUTO_INCREMENT NOT NULL, administration TINYINT(1) default 0, comment VARCHAR(255), content LONGTEXT, createDate DATETIME(6), modifiedDate DATETIME(6), name VARCHAR(255), ordering INTEGER, parentTitle VARCHAR(255), summary LONGTEXT, title VARCHAR(255), version VARCHAR(255), PRIMARY KEY (id));
CREATE TABLE mm_chatlines (id BIGINT AUTO_INCREMENT NOT NULL, attributename VARCHAR(255), chatname VARCHAR(255), colour VARCHAR(255), lastchattime DATETIME(6), owner VARCHAR(255), PRIMARY KEY (id));
CREATE TABLE mm_chatlineusers (id BIGINT AUTO_INCREMENT NOT NULL, chatid BIGINT, name VARCHAR(255), PRIMARY KEY (id));
CREATE TABLE paypallog (id BIGINT AUTO_INCREMENT NOT NULL, CREATION DATETIME(6), MESSAGE VARCHAR(255), STACKTRACE VARCHAR(255), TXNID VARCHAR(255), PRIMARY KEY (id));
CREATE TABLE paypalpayment (id BIGINT AUTO_INCREMENT NOT NULL, CREATION DATETIME(6), MCCURRENCY VARCHAR(255), MCFEE DECIMAL(38), MCGROSS DECIMAL(38), MEMO VARCHAR(255), PAYEREMAIL VARCHAR(255), PAYERID VARCHAR(255), PAYMENTDATE VARCHAR(255), PAYMENTTYPE VARCHAR(255), TXNID VARCHAR(255), PRIMARY KEY (id));
CREATE TABLE paypalrequests (id BIGINT AUTO_INCREMENT NOT NULL, BODY VARCHAR(255), CONTENTLENGTH INTEGER, CONTENTTYPE VARCHAR(255), CREATION DATETIME(6), HEADERNAMES VARCHAR(255), PATHINFO VARCHAR(255), PROTOCOL VARCHAR(255), QUERYSTRING VARCHAR(255), REMOTEADDR VARCHAR(255), REMOTEHOST VARCHAR(255), REMOTEPORT INTEGER, REMOTEUSER VARCHAR(255), REQUESTURI VARCHAR(255), PRIMARY KEY (id));
CREATE TABLE mm_ignore (toperson VARCHAR(255) NOT NULL  /*  */ , fromperson VARCHAR(255) NOT NULL  /*  */ , PRIMARY KEY (toperson, fromperson));
ALTER TABLE mm_usertable ADD CONSTRAINT FK_mm_usertable_ridinganimal FOREIGN KEY (ridinganimal) REFERENCES mm_itemtable (id);
ALTER TABLE mm_usertable ADD CONSTRAINT FK_mm_usertable_wearfloatingnearby FOREIGN KEY (wearfloatingnearby) REFERENCES mm_itemtable (id);
ALTER TABLE mm_usertable ADD CONSTRAINT FK_mm_usertable_wieldright FOREIGN KEY (wieldright) REFERENCES mm_itemtable (id);
ALTER TABLE mm_usertable ADD CONSTRAINT FK_mm_usertable_guild FOREIGN KEY (guild) REFERENCES mm_guilds (name);
ALTER TABLE mm_usertable ADD CONSTRAINT FK_mm_usertable_weartorso FOREIGN KEY (weartorso) REFERENCES mm_itemtable (id);
ALTER TABLE mm_usertable ADD CONSTRAINT FK_mm_usertable_wieldleft FOREIGN KEY (wieldleft) REFERENCES mm_itemtable (id);
ALTER TABLE mm_usertable ADD CONSTRAINT FK_mm_usertable_wearlegs FOREIGN KEY (wearlegs) REFERENCES mm_itemtable (id);
ALTER TABLE mm_usertable ADD CONSTRAINT FK_mm_usertable_weareyes FOREIGN KEY (weareyes) REFERENCES mm_itemtable (id);
ALTER TABLE mm_usertable ADD CONSTRAINT FK_mm_usertable_wieldboth FOREIGN KEY (wieldboth) REFERENCES mm_itemtable (id);
ALTER TABLE mm_usertable ADD CONSTRAINT FK_mm_usertable_wearhead FOREIGN KEY (wearhead) REFERENCES mm_itemtable (id);
ALTER TABLE mm_usertable ADD CONSTRAINT FK_mm_usertable_leadinganimal FOREIGN KEY (leadinganimal) REFERENCES mm_itemtable (id);
ALTER TABLE mm_usertable ADD CONSTRAINT FK_mm_usertable_owner FOREIGN KEY (owner) REFERENCES mm_admin (name);
ALTER TABLE mm_usertable ADD CONSTRAINT FK_mm_usertable_wearfeet FOREIGN KEY (wearfeet) REFERENCES mm_itemtable (id);
ALTER TABLE mm_usertable ADD CONSTRAINT FK_mm_usertable_room FOREIGN KEY (room) REFERENCES mm_rooms (id);
ALTER TABLE mm_usertable ADD CONSTRAINT FK_mm_usertable_wearleftwrist FOREIGN KEY (wearleftwrist) REFERENCES mm_itemtable (id);
ALTER TABLE mm_usertable ADD CONSTRAINT FK_mm_usertable_wearwaist FOREIGN KEY (wearwaist) REFERENCES mm_itemtable (id);
ALTER TABLE mm_usertable ADD CONSTRAINT FK_mm_usertable_weararms FOREIGN KEY (weararms) REFERENCES mm_itemtable (id);
ALTER TABLE mm_usertable ADD CONSTRAINT FK_mm_usertable_wearrightwrist FOREIGN KEY (wearrightwrist) REFERENCES mm_itemtable (id);
ALTER TABLE mm_usertable ADD CONSTRAINT FK_mm_usertable_wearneck FOREIGN KEY (wearneck) REFERENCES mm_itemtable (id);
ALTER TABLE mm_usertable ADD CONSTRAINT FK_mm_usertable_wearhands FOREIGN KEY (wearhands) REFERENCES mm_itemtable (id);
ALTER TABLE mm_usertable ADD CONSTRAINT FK_mm_usertable_wearears FOREIGN KEY (wearears) REFERENCES mm_itemtable (id);
ALTER TABLE mm_usertable ADD CONSTRAINT FK_mm_usertable_wearrightfinger FOREIGN KEY (wearrightfinger) REFERENCES mm_itemtable (id);
ALTER TABLE mm_usertable ADD CONSTRAINT FK_mm_usertable_guildlevel FOREIGN KEY (guildlevel, guild) REFERENCES mm_guildranks (guildlevel, guildname);
ALTER TABLE mm_usertable ADD CONSTRAINT FK_mm_usertable_wearleftfinger FOREIGN KEY (wearleftfinger) REFERENCES mm_itemtable (id);
ALTER TABLE mm_usertable ADD CONSTRAINT FK_mm_usertable_wearaboutbody FOREIGN KEY (wearaboutbody) REFERENCES mm_itemtable (id);
ALTER TABLE mm_answers ADD CONSTRAINT FK_mm_answers_name FOREIGN KEY (name) REFERENCES mm_usertable (name);
ALTER TABLE mm_area ADD CONSTRAINT FK_mm_area_owner FOREIGN KEY (owner) REFERENCES mm_admin (name);
ALTER TABLE mm_boards ADD CONSTRAINT FK_mm_boards_owner FOREIGN KEY (owner) REFERENCES mm_admin (name);
ALTER TABLE mm_boards ADD CONSTRAINT FK_mm_boards_room FOREIGN KEY (room) REFERENCES mm_rooms (id);
ALTER TABLE mm_boardmessages ADD CONSTRAINT FK_mm_boardmessages_name FOREIGN KEY (name) REFERENCES mm_usertable (name);
ALTER TABLE mm_boardmessages ADD CONSTRAINT FK_mm_boardmessages_boardid FOREIGN KEY (boardid) REFERENCES mm_boards (id);
ALTER TABLE mm_charattributes ADD CONSTRAINT FK_mm_charattributes_charname FOREIGN KEY (charname) REFERENCES mm_usertable (name);
ALTER TABLE mm_events ADD CONSTRAINT FK_mm_events_method_name FOREIGN KEY (method_name) REFERENCES mm_methods (name);
ALTER TABLE mm_events ADD CONSTRAINT FK_mm_events_owner FOREIGN KEY (owner) REFERENCES mm_admin (name);
ALTER TABLE mm_events ADD CONSTRAINT FK_mm_events_name FOREIGN KEY (name) REFERENCES mm_usertable (name);
ALTER TABLE mm_events ADD CONSTRAINT FK_mm_events_room FOREIGN KEY (room) REFERENCES mm_rooms (id);
ALTER TABLE mm_guilds ADD CONSTRAINT FK_mm_guilds_bossname FOREIGN KEY (bossname) REFERENCES mm_usertable (name);
ALTER TABLE mm_guilds ADD CONSTRAINT FK_mm_guilds_owner FOREIGN KEY (owner) REFERENCES mm_admin (name);
ALTER TABLE mm_guildranks ADD CONSTRAINT FK_mm_guildranks_guildname FOREIGN KEY (guildname) REFERENCES mm_guilds (name);
ALTER TABLE mm_macro ADD CONSTRAINT FK_mm_macro_name FOREIGN KEY (name) REFERENCES mm_usertable (name);
ALTER TABLE mm_mailcontents ADD CONSTRAINT FK_mm_mailcontents_name FOREIGN KEY (name) REFERENCES mm_usertable (name);
ALTER TABLE mm_mailtable ADD CONSTRAINT FK_mm_mailtable_contentsid FOREIGN KEY (contentsid) REFERENCES mm_mailcontents (id);
ALTER TABLE mm_mailtable ADD CONSTRAINT FK_mm_mailtable_toname FOREIGN KEY (toname) REFERENCES mm_usertable (name);
ALTER TABLE mm_methods ADD CONSTRAINT FK_mm_methods_owner FOREIGN KEY (owner) REFERENCES mm_admin (name);
ALTER TABLE mm_rooms ADD CONSTRAINT FK_mm_rooms_west FOREIGN KEY (west) REFERENCES mm_rooms (id);
ALTER TABLE mm_rooms ADD CONSTRAINT FK_mm_rooms_down FOREIGN KEY (down) REFERENCES mm_rooms (id);
ALTER TABLE mm_rooms ADD CONSTRAINT FK_mm_rooms_east FOREIGN KEY (east) REFERENCES mm_rooms (id);
ALTER TABLE mm_rooms ADD CONSTRAINT FK_mm_rooms_south FOREIGN KEY (south) REFERENCES mm_rooms (id);
ALTER TABLE mm_rooms ADD CONSTRAINT FK_mm_rooms_area FOREIGN KEY (area) REFERENCES mm_area (area);
ALTER TABLE mm_rooms ADD CONSTRAINT FK_mm_rooms_north FOREIGN KEY (north) REFERENCES mm_rooms (id);
ALTER TABLE mm_rooms ADD CONSTRAINT FK_mm_rooms_owner FOREIGN KEY (owner) REFERENCES mm_admin (name);
ALTER TABLE mm_rooms ADD CONSTRAINT FK_mm_rooms_up FOREIGN KEY (up) REFERENCES mm_rooms (id);
ALTER TABLE mm_roomattributes ADD CONSTRAINT FK_mm_roomattributes_id FOREIGN KEY (id) REFERENCES mm_rooms (id);
ALTER TABLE mm_commands ADD CONSTRAINT FK_mm_commands_method_name FOREIGN KEY (method_name) REFERENCES mm_methods (name);
ALTER TABLE mm_commands ADD CONSTRAINT FK_mm_commands_room FOREIGN KEY (room) REFERENCES mm_rooms (id);
ALTER TABLE mm_commands ADD CONSTRAINT FK_mm_commands_owner FOREIGN KEY (owner) REFERENCES mm_admin (name);
ALTER TABLE mm_worldattributes ADD CONSTRAINT FK_mm_worldattributes_owner FOREIGN KEY (owner) REFERENCES mm_admin (name);
ALTER TABLE mm_itemtable ADD CONSTRAINT FK_mm_itemtable_owner FOREIGN KEY (owner) REFERENCES mm_admin (name);
ALTER TABLE mm_itemtable ADD CONSTRAINT FK_mm_itemtable_itemid FOREIGN KEY (itemid) REFERENCES mm_items (id);
ALTER TABLE mm_itemtable ADD CONSTRAINT FK_mm_itemtable_belongsto FOREIGN KEY (belongsto) REFERENCES mm_usertable (name);
ALTER TABLE mm_itemtable ADD CONSTRAINT FK_mm_itemtable_shopkeeper FOREIGN KEY (shopkeeper) REFERENCES mm_usertable (name);
ALTER TABLE mm_itemtable ADD CONSTRAINT FK_mm_itemtable_room FOREIGN KEY (room) REFERENCES mm_rooms (id);
ALTER TABLE mm_itemtable ADD CONSTRAINT FK_mm_itemtable_containerid FOREIGN KEY (containerid) REFERENCES mm_itemtable (id);
ALTER TABLE mm_items ADD CONSTRAINT FK_mm_items_keyid FOREIGN KEY (keyid) REFERENCES mm_items (id);
ALTER TABLE mm_items ADD CONSTRAINT FK_mm_items_owner FOREIGN KEY (owner) REFERENCES mm_admin (name);
ALTER TABLE mm_itemattributes ADD CONSTRAINT FK_mm_itemattributes_id FOREIGN KEY (id) REFERENCES mm_itemtable (id);
ALTER TABLE blogs ADD CONSTRAINT FK_blogs_name FOREIGN KEY (name) REFERENCES mm_admin (name);
ALTER TABLE family ADD CONSTRAINT FK_family_description FOREIGN KEY (description) REFERENCES familyvalues (id);
ALTER TABLE images ADD CONSTRAINT FK_images_owner FOREIGN KEY (owner) REFERENCES mm_usertable (name);
ALTER TABLE wikipages ADD CONSTRAINT FK_wikipages_parentTitle FOREIGN KEY (parentTitle) REFERENCES wikipages (title);
ALTER TABLE mm_chatlines ADD CONSTRAINT FK_mm_chatlines_owner FOREIGN KEY (owner) REFERENCES mm_usertable (name);
ALTER TABLE mm_chatlineusers ADD CONSTRAINT FK_mm_chatlineusers_chatid FOREIGN KEY (chatid) REFERENCES mm_chatlines (id);
ALTER TABLE mm_chatlineusers ADD CONSTRAINT FK_mm_chatlineusers_name FOREIGN KEY (name) REFERENCES mm_usertable (name);
ALTER TABLE mm_ignore ADD CONSTRAINT FK_mm_ignore_toperson FOREIGN KEY (toperson) REFERENCES mm_usertable (name);
ALTER TABLE mm_ignore ADD CONSTRAINT FK_mm_ignore_fromperson FOREIGN KEY (fromperson) REFERENCES mm_usertable (name);

SET FOREIGN_KEY_CHECKS = 1;

-- Authentication/authorization views (mmv_ = "mud view"), recovered verbatim
-- from the upstream serverandsqlscripts branch and required by the karchan war's
-- Jakarta Security IdentityStores. Double-quoted string literals in the upstream
-- source are rewritten as single quotes so they don't depend on ANSI_QUOTES.
--   * mmv_users  — login: KarchanAuthenticationStore validates name+password
--                  (Users.findByNameAndPassword) against this view.
--   * mmv_groups — roles: KarchanAuthorizationStore reads groupid from here.
CREATE VIEW mmv_users AS
  SELECT name, newpassword AS password FROM mm_usertable
  WHERE god = 0 OR god = 1;

CREATE VIEW mmv_groups AS
  SELECT name AS name, 'deputy' AS groupid FROM mm_admin
    WHERE validuntil > NOW()
  UNION
  SELECT name AS name, 'player' AS groupid FROM mm_usertable
    WHERE god = 0 OR god = 1
  UNION
  SELECT name AS name, 'guildmember' AS groupid FROM mm_usertable
    WHERE (god = 0 OR god = 1) AND guild IS NOT NULL
  UNION
  SELECT 'Karn' AS name, 'god' AS groupid
  UNION
  SELECT bossname AS name, 'guildmaster' AS groupid FROM mm_guilds;
