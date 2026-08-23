/*
 * Copyright (C) 2026 Faela
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <http://www.gnu.org/licenses/>.
 */
package mmud.testing.tests.encryption;

import mmud.encryption.PasswordHasher;
import org.testng.annotations.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Tests for the PBKDF2 hasher and — most importantly — the legacy dual-read path. If the legacy
 * assertion below fails, every seeded and pre-migration account is locked out, so it is the
 * highest-consequence check in the password migration.
 */
public class PasswordHasherTest
{

  /**
   * SHA-512("secret") == MariaDB SHA2('secret', 512) == what the old scheme and the dev seed store.
   */
  private static final String LEGACY_SECRET_HASH =
    "bd2b1aaf7ef4f09be9f52ce2d8d599674d81aa9d6a4421696dc4d93dd0619d682ce56b4d64a9ef097761ced99e0f67265b5f76085e5b0ee7ca4696b2ad6fe2b2";

  @Test
  public void verifiesLegacySha512HashSoSeededAndExistingAccountsStillLogIn()
  {
    assertThat(PasswordHasher.verify("secret", LEGACY_SECRET_HASH)).isTrue();
    assertThat(PasswordHasher.verify("wrong", LEGACY_SECRET_HASH)).isFalse();
  }

  @Test
  public void hashesAndVerifiesModernPassword()
  {
    String stored = PasswordHasher.hash("hunter2");
    assertThat(stored).startsWith("pbkdf2-sha512$");
    assertThat(PasswordHasher.verify("hunter2", stored)).isTrue();
    assertThat(PasswordHasher.verify("Hunter2", stored)).isFalse();
    assertThat(PasswordHasher.verify("", stored)).isFalse();
  }

  @Test
  public void usesARandomSaltSoEqualPasswordsDoNotCollide()
  {
    assertThat(PasswordHasher.hash("secret")).isNotEqualTo(PasswordHasher.hash("secret"));
  }

  @Test
  public void recognisesStoredHashesVersusPlaintext()
  {
    assertThat(PasswordHasher.isHash(LEGACY_SECRET_HASH)).isTrue();
    assertThat(PasswordHasher.isHash(PasswordHasher.hash("x12345"))).isTrue();
    assertThat(PasswordHasher.isHash("secret")).isFalse();       // plaintext
    assertThat(PasswordHasher.isHash("deadbeef")).isFalse();     // hex but wrong length
    assertThat(PasswordHasher.isHash(null)).isFalse();
  }

  @Test
  public void flagsOnlyLegacyHashesForRehash()
  {
    assertThat(PasswordHasher.needsRehash(LEGACY_SECRET_HASH)).isTrue();
    assertThat(PasswordHasher.needsRehash(PasswordHasher.hash("secret"))).isFalse();
  }

  @Test
  public void nullStoredOrPlaintextNeverVerifies()
  {
    assertThat(PasswordHasher.verify(null, LEGACY_SECRET_HASH)).isFalse();
    assertThat(PasswordHasher.verify("secret", null)).isFalse();
    assertThat(PasswordHasher.verify("secret", "not-a-hash")).isFalse();
  }
}
