-- ADR-0003 Phase 1 (Slice 3) — command identity is not the rendered phrase.
--
-- Folding the special gestures revealed that the typed verb (the command key) and the rendered language are
-- different concepts: you type "curtsey" but it renders "drop a curtsey" / "drops a curtsey"; "eyebrow"
-- renders "raise an eyebrow" / "raises an eyebrow". The old per-gesture Java classes encoded that distinction
-- implicitly; the data model now encodes it explicitly, so bow/curtsey/eyebrow fold with IDENTICAL output.
--
--   name (key)   first_person_phrase   third_person_phrase
--   bow          bow                   bows
--   curtsey      drop a curtsey        drops a curtsey
--   eyebrow      raise an eyebrow      raises an eyebrow
--   smile        smile                 smiles

ALTER TABLE mm_emotions
  CHANGE COLUMN thirdperson third_person_phrase VARCHAR(64) NOT NULL,
  ADD COLUMN first_person_phrase VARCHAR(64) NOT NULL DEFAULT '' AFTER name;
