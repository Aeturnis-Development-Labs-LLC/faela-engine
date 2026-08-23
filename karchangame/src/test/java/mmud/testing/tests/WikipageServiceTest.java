/*
 * Copyright (C) 2026 Aeturnis Development Labs, LLC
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
package mmud.testing.tests;

import java.util.List;

import jakarta.persistence.EntityManager;
import jakarta.persistence.TypedQuery;
import mmud.database.entities.characters.User;
import mmud.database.entities.game.Area;
import mmud.database.entities.game.Guild;
import mmud.database.entities.game.Room;
import mmud.database.entities.web.Wikipage;
import mmud.database.enums.Sex;
import mmud.exceptions.MudException;
import mmud.services.LogService;
import mmud.services.WikipageService;
import mmud.testing.TestingConstants;
import org.mockito.ArgumentCaptor;
import org.testng.annotations.BeforeMethod;
import org.testng.annotations.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Proves the canonical-page invariant, not merely creation: {@code ensure*} is idempotent
 * (create-if-absent, never a duplicate), the derived title/URL are stable, and the reserved
 * namespaces are recognised.
 *
 * @author Aeturnis Development Labs
 */
public class WikipageServiceTest
{
  private User marvin;
  private Guild guild;

  @BeforeMethod
  public void setUp() throws MudException
  {
    Area area = TestingConstants.getArea();
    Room room = TestingConstants.getRoom(area);
    marvin = TestingConstants.getMarvin(room);
    guild = TestingConstants.getGuild(marvin);
  }

  private WikipageService serviceWith(EntityManager em)
  {
    WikipageService service = new WikipageService();
    service.setEntityManager(em);
    service.setLogService(mock(LogService.class));
    return service;
  }

  @SuppressWarnings("unchecked")
  private void stubExistence(EntityManager em, List<Wikipage> result)
  {
    TypedQuery<Wikipage> query = mock(TypedQuery.class);
    when(em.createNamedQuery(eq("Wikipage.checkExistenceOfWikipage"), eq(Wikipage.class))).thenReturn(query);
    when(query.setParameter(anyString(), any())).thenReturn(query);
    when(query.getResultList()).thenReturn(result);
  }

  @Test
  public void createsPersonPageWhenAbsent()
  {
    EntityManager em = mock(EntityManager.class);
    stubExistence(em, List.of()); // nothing exists yet -> create
    WikipageService service = serviceWith(em);

    service.ensurePersonPage(marvin);

    ArgumentCaptor<Wikipage> captor = ArgumentCaptor.forClass(Wikipage.class);
    verify(em, times(1)).persist(captor.capture());
    Wikipage page = captor.getValue();
    assertThat(page.getTitle()).isEqualTo("Person:Marvin");
    assertThat(page.getName()).isEqualTo("Marvin");
    assertThat(page.getAdministration()).isFalse();
    assertThat(page.getVersion()).isEqualTo("1.0");
    assertThat(page.getContent()).isNotBlank();
  }

  @Test
  public void doesNotDuplicateExistingPersonPage()
  {
    EntityManager em = mock(EntityManager.class);
    stubExistence(em, List.of(new Wikipage("Person:Marvin"))); // already exists -> skip
    WikipageService service = serviceWith(em);

    service.ensurePersonPage(marvin);

    verify(em, never()).persist(any());
  }

  @Test
  public void createsGuildPageWhenAbsent()
  {
    EntityManager em = mock(EntityManager.class);
    stubExistence(em, List.of());
    WikipageService service = serviceWith(em);

    service.ensureGuildPage(guild);

    ArgumentCaptor<Wikipage> captor = ArgumentCaptor.forClass(Wikipage.class);
    verify(em, times(1)).persist(captor.capture());
    assertThat(captor.getValue().getTitle()).isEqualTo("Guild:" + guild.getName());
  }

  @Test
  public void personStubSeedsFromCharacterSheet() throws Exception
  {
    User karcas = new User();
    karcas.setName("Karcas");
    karcas.setRace("human");
    karcas.setSex(Sex.MALE);
    karcas.setAge("adult");
    karcas.setHeight("tall");
    karcas.setTitle("the Bold");
    EntityManager em = mock(EntityManager.class);
    stubExistence(em, List.of());
    WikipageService service = serviceWith(em);

    service.ensurePersonPage(karcas);

    ArgumentCaptor<Wikipage> captor = ArgumentCaptor.forClass(Wikipage.class);
    verify(em, times(1)).persist(captor.capture());
    String content = captor.getValue().getContent();
    assertThat(content).contains("Karcas, the Bold,");
    assertThat(content).contains("adult, tall, male human");
  }

  /** A minimally-filled character (no sex/race/appearance) must still get valid,
   *  non-blank content — the field that would otherwise fail @Size(min=1) or NPE. */
  @Test
  public void personStubIsValidWithEmptySheet() throws Exception
  {
    User nomad = new User();
    nomad.setName("Nomad"); // name only; every sheet field null
    EntityManager em = mock(EntityManager.class);
    stubExistence(em, List.of());
    WikipageService service = serviceWith(em);

    service.ensurePersonPage(nomad);

    ArgumentCaptor<Wikipage> captor = ArgumentCaptor.forClass(Wikipage.class);
    verify(em, times(1)).persist(captor.capture());
    assertThat(captor.getValue().getContent()).isNotBlank();
    assertThat(captor.getValue().getContent()).contains("Nomad");
  }

  @Test
  public void reservedNamespaceDetection()
  {
    assertThat(WikipageService.isReservedNamespace("Person:Marvin")).isTrue();
    assertThat(WikipageService.isReservedNamespace("Guild:Sentinels")).isTrue();
    assertThat(WikipageService.isReservedNamespace("FrontPage")).isFalse();
    assertThat(WikipageService.isReservedNamespace(null)).isFalse();
  }

  @Test
  public void guildPageUrlDerivesFromName()
  {
    assertThat(WikipageService.guildPageUrl("Sentinels")).isEqualTo("/wiki/Guild:Sentinels.html");
  }
}
