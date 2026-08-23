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
package mmud.encryption;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.security.spec.InvalidKeySpecException;
import java.util.Base64;

import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;

/**
 * Salted, adaptive password hashing (PBKDF2-HMAC-SHA512) with dual-read support for the legacy
 * scheme it replaces.
 * <p>
 * The old scheme was unsalted, single-round, hex-encoded SHA-512 ({@link HexEncoder} + {@link Hash}):
 * fast, GPU-friendly, rainbow-tableable, and with identical passwords colliding. New passwords are
 * stored as a self-describing string {@code pbkdf2-sha512$<iterations>$<base64 salt>$<base64 hash>};
 * {@link #verify} still accepts a legacy 128-hex hash so existing/seeded accounts keep working, and
 * {@link #needsRehash} lets the login path transparently upgrade them ("rehash on login"). Uses only
 * the JDK ({@code javax.crypto}), so it lives in this plain entity JAR with no new dependency.
 */
public final class PasswordHasher
{

  private static final String PBKDF2_PREFIX = "pbkdf2-sha512$";

  private static final String PBKDF2_ALGORITHM = "PBKDF2WithHmacSHA512";

  /**
   * Cost factor. OWASP's PBKDF2-HMAC-SHA512 guidance is ~120k; kept here as a self-describing part of
   * the stored string so it can be raised later without breaking existing hashes.
   */
  private static final int ITERATIONS = 120_000;

  private static final int SALT_BYTES = 16;

  private static final int HASH_BITS = 512;

  private static final int LEGACY_HEX_LENGTH = 128;

  private static final SecureRandom RANDOM = new SecureRandom();

  private static final Base64.Encoder B64_ENC = Base64.getEncoder().withoutPadding();

  private static final Base64.Decoder B64_DEC = Base64.getDecoder();

  private PasswordHasher()
  {
  }

  /**
   * Hashes a plaintext password into a self-describing {@code pbkdf2-sha512$...} string.
   */
  public static String hash(String plaintext)
  {
    byte[] salt = new byte[SALT_BYTES];
    RANDOM.nextBytes(salt);
    byte[] hash = pbkdf2(plaintext, salt, ITERATIONS);
    return PBKDF2_PREFIX + ITERATIONS + "$" + B64_ENC.encodeToString(salt) + "$" + B64_ENC.encodeToString(hash);
  }

  /**
   * True if {@code s} is already a stored hash — a modern PBKDF2 string or a legacy 128-char hex
   * SHA-512 — rather than a plaintext password. Used to avoid double-hashing when a trusted caller
   * (e.g. an admin form round-tripping the unchanged value) passes back an existing hash. Only
   * trusted callers reach the password setters, so accepting a pre-hashed value here is not a new
   * attack surface.
   */
  public static boolean isHash(String s)
  {
    return s != null && (s.startsWith(PBKDF2_PREFIX) || isLegacyHex(s));
  }

  /**
   * True if the stored hash is a legacy (unsalted SHA-512) hash that should be upgraded to PBKDF2 the
   * next time the password is successfully verified.
   */
  public static boolean needsRehash(String stored)
  {
    return isLegacyHex(stored);
  }

  /**
   * Verifies a plaintext password against a stored hash — modern PBKDF2 or legacy SHA-512 — in
   * constant time.
   */
  public static boolean verify(String plaintext, String stored)
  {
    if (plaintext == null || stored == null)
    {
      return false;
    }
    if (stored.startsWith(PBKDF2_PREFIX))
    {
      return verifyPbkdf2(plaintext, stored);
    }
    if (isLegacyHex(stored))
    {
      // Reuse the exact function that produced legacy hashes, so the comparison is byte-identical
      // (HexEncoder zero-pads BigInteger output to 128 hex chars, matching MariaDB SHA2(x,512)).
      String legacy = new HexEncoder(LEGACY_HEX_LENGTH).encrypt(plaintext, Hash.SHA_512);
      return constantTimeEquals(legacy, stored);
    }
    return false;
  }

  private static boolean verifyPbkdf2(String plaintext, String stored)
  {
    String[] parts = stored.substring(PBKDF2_PREFIX.length()).split("\\$");
    if (parts.length != 3)
    {
      return false;
    }
    try
    {
      int iterations = Integer.parseInt(parts[0]);
      byte[] salt = B64_DEC.decode(parts[1]);
      byte[] expected = B64_DEC.decode(parts[2]);
      byte[] actual = pbkdf2(plaintext, salt, iterations);
      return MessageDigest.isEqual(expected, actual);
    } catch (RuntimeException e)
    {
      return false;
    }
  }

  private static byte[] pbkdf2(String plaintext, byte[] salt, int iterations)
  {
    PBEKeySpec spec = new PBEKeySpec(plaintext.toCharArray(), salt, iterations, HASH_BITS);
    try
    {
      SecretKeyFactory skf = SecretKeyFactory.getInstance(PBKDF2_ALGORITHM);
      return skf.generateSecret(spec).getEncoded();
    } catch (NoSuchAlgorithmException | InvalidKeySpecException e)
    {
      throw new IllegalStateException("PBKDF2 unavailable", e);
    } finally
    {
      spec.clearPassword();
    }
  }

  private static boolean isLegacyHex(String s)
  {
    if (s == null || s.length() != LEGACY_HEX_LENGTH)
    {
      return false;
    }
    for (int i = 0; i < s.length(); i++)
    {
      char c = s.charAt(i);
      if (!((c >= '0' && c <= '9') || (c >= 'a' && c <= 'f') || (c >= 'A' && c <= 'F')))
      {
        return false;
      }
    }
    return true;
  }

  private static boolean constantTimeEquals(String a, String b)
  {
    return MessageDigest.isEqual(a.getBytes(StandardCharsets.UTF_8), b.getBytes(StandardCharsets.UTF_8));
  }
}
