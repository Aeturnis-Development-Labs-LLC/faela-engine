/*
 * Copyright (C) 2018 maartenl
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
package org.karchan.menus;

import java.util.Optional;
import static org.assertj.core.api.Assertions.assertThat;
import org.testng.annotations.AfterClass;
import org.testng.annotations.AfterMethod;
import org.testng.annotations.BeforeClass;
import org.testng.annotations.BeforeMethod;
import org.testng.annotations.Test;

/**
 *
 * @author maartenl
 */
public class MenuFactoryTest
{

  public MenuFactoryTest()
  {
  }

  @Test
  public void rootVisibleMenuFindTest()
  {
    Optional<Menu> findMenu = MenuFactory.getRootMenu().findVisibleMenu("/introduction.html");

    assertThat(findMenu).isPresent();
    assertThat(findMenu.get().getUrl()).isEqualTo("/introduction.html");
    assertThat(findMenu.get().getName()).isEqualTo("Introduction");
  }
  
  @Test
  public void rootVisibleMenuFindMainTest()
  {
    Optional<Menu> findMenu = MenuFactory.getRootMenu().findVisibleMenu("/index.html");

    assertThat(findMenu).isPresent();
    assertThat(findMenu.get().getUrl()).isEqualTo("/index.html");
    assertThat(findMenu.get().getName()).isEqualTo("Welcome");
  }

  @Test
  public void rootVisibleMenuNotFindTest()
  {
    Optional<Menu> findMenu = MenuFactory.getRootMenu().findVisibleMenu("/instroduction.html");

    assertThat(findMenu).isNotPresent();
  }

  @Test
  public void rootMenuFindTest()
  {
    Optional<Menu> findMenu = MenuFactory.findMenu("/notFound.html");

    assertThat(findMenu).isPresent();
    assertThat(findMenu.get().getUrl()).isEqualTo("/notFound.html");
    assertThat(findMenu.get().getName()).isEqualTo("Not found");
  }

  @Test
  public void rootMenuNotFindTest()
  {
    Optional<Menu> findMenu = MenuFactory.findMenu("/instroduction.html");

    assertThat(findMenu).isNotPresent();
  }


  @Test
  public void theBookMenuIsOnlyThereWhenABookIsMounted() throws Exception
  {
    // M11 A2: nothing about a book is compiled in — no menu, no title — until SitePresentation mounts one.
    MenuFactory.registerBook(org.karchan.oldpages.OldPages.Book.NONE);
    assertThat(MenuFactory.findMenu("/pages/index.html")).isNotPresent();
    assertThat(MenuFactory.getNavigationBarMenus()).extracting(Menu::getUrl).doesNotContain("/pages/index.html");

    java.nio.file.Path dir = java.nio.file.Files.createTempDirectory("menu-book");
    java.nio.file.Files.writeString(dir.resolve("book.json"),
      "{\"title\":\"A Test Book\",\"arcs\":[{\"key\":\"I\",\"label\":\"Arc I\",\"chapters\":[{\"roman\":\"I\",\"title\":\"One\",\"file\":\"01.html\"}]}]}");
    MenuFactory.registerBook(org.karchan.oldpages.OldPages.load(dir));
    java.util.List<Menu> nav = MenuFactory.getNavigationBarMenus();
    int book = nav.stream().map(Menu::getUrl).toList().indexOf("/pages/index.html");
    int newCharacter = nav.stream().map(Menu::getUrl).toList().indexOf("/new_character.html");
    assertThat(book).isEqualTo(newCharacter + 1);                       // right after "New character"
    assertThat(nav.get(book).getName()).isEqualTo("A Test Book");       // the mount names it
    assertThat(MenuFactory.findMenu("/pages/index.html")).isPresent();

    MenuFactory.registerBook(org.karchan.oldpages.OldPages.Book.NONE);  // idempotent removal
    assertThat(MenuFactory.findMenu("/pages/index.html")).isNotPresent();
  }
}
