-- Milestone 3, Task 3 — modern password hashing.
--
-- The old scheme stored an unsalted, single-round hex SHA-512 (exactly 128 chars).
-- New passwords use a salted, adaptive KDF whose self-describing string
-- (pbkdf2-sha512$<iterations>$<salt>$<hash>) is ~133 chars, so the column must
-- widen. Legacy 128-hex hashes still fit and still verify (dual-read), and are
-- upgraded to PBKDF2 the next time the player logs in.
ALTER TABLE mm_usertable MODIFY newpassword VARCHAR(255);
