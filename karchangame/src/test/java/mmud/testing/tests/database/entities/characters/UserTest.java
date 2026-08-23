/*
 *  Copyright (C) 2012 maartenl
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
package mmud.testing.tests.database.entities.characters;

import mmud.database.entities.characters.User;
import mmud.exceptions.MudException;
import org.testng.annotations.*;

import java.io.IOException;

import static org.assertj.core.api.AssertionsForClassTypes.assertThat;

/**
 *
 * @author maartenl
 */
public class UserTest
{

  public UserTest()
  {
  }

  @BeforeClass
  public void setUpClass()
  {
  }

  @AfterClass
  public void tearDownClass()
  {
  }

  @BeforeMethod
  public void setUp()
  {
  }

  @AfterMethod
  public void tearDown()
  {
  }

  @Test
  public void testSetNewPassword()
  {
    User person = new User();
    person.setNewpassword("secret");
    // Passwords are now salted PBKDF2, so there is no fixed hash to assert — check behaviour.
    assertThat(person.getNewpassword()).startsWith("pbkdf2-sha512$");
    assertThat(person.verifyPassword("secret")).isTrue();
    assertThat(person.verifyPassword("wrong")).isFalse();
  }

  @Test
  public void testSetNewPasswordTwice()
  {
    User person = new User();
    person.setNewpassword("secret");
    person.setNewpassword("differentsecret");
    assertThat(person.verifyPassword("differentsecret")).isTrue();
    assertThat(person.verifyPassword("secret")).isFalse();
  }

  /**
   * Unable to clear password. Can only set it to a different value.
   */
  @Test
  public void testSetNewPasswordEmpty()
  {
    User person = new User();
    person.setNewpassword("secret");
    person.setNewpassword(null);
    assertThat(person.verifyPassword("secret")).isTrue();
  }

  @Test(expectedExceptions = MudException.class, expectedExceptionsMessageRegExp = "A password should be at least 5 characters long.")
  public void testSetNewPasswordBadly() throws IOException
  {
    User person = new User();
    person.setNewpassword("itsa");
  }

  /**
   * A value that is already a stored hash (here, a legacy 128-char hex SHA-512) is stored
   * verbatim rather than re-hashed. This keeps the admin edit form's round-trip of an unchanged
   * password working and prevents double-hashing.
   */
  @Test
  public void testSetNewPasswordAlreadyHashed()
  {
    User person = new User();
    person.setNewpassword("woahnelly");
    person.setNewpassword("bd2b1aaf7ef4f09be9f52ce2d8d599674d81aa9d6a4421696dc4d93dd0619d682ce56b4d64a9ef097761ced99e0f67265b5f76085e5b0ee7ca4696b2ad6fe2b2");
    assertThat(person.getNewpassword()).isEqualTo("bd2b1aaf7ef4f09be9f52ce2d8d599674d81aa9d6a4421696dc4d93dd0619d682ce56b4d64a9ef097761ced99e0f67265b5f76085e5b0ee7ca4696b2ad6fe2b2");
  }
}
