/*
 * Copyright (C) 2014 maartenl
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
package mmud.rest.services.admin;

import java.util.logging.Logger;

import jakarta.annotation.security.DeclareRoles;
import jakarta.annotation.security.RolesAllowed;
import jakarta.enterprise.event.Event;
import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.transaction.Transactional;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.DELETE;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.PUT;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.core.SecurityContext;
import jakarta.ws.rs.core.UriInfo;
import mmud.database.entities.game.Admin;
import mmud.database.entities.game.Emotion;
import mmud.exceptions.MudWebException;
import mmud.rest.webentities.admin.AdminEmotion;
import mmud.services.EmoteVocabularyChanged;
import mmud.services.LogService;

/**
 * Deputy CRUD for the emote vocabulary (ADR-0003 Phase 1). Emotes are authored World data: a mutation fires
 * an {@link EmoteVocabularyChanged} event that is observed <b>only after the transaction commits</b>
 * ({@code AFTER_SUCCESS}), so the runtime vocabulary reflects <i>committed</i> World state and takes effect
 * with <b>no rebuild or redeploy</b>. Validation runs first (a rejected write never fires the event); on
 * rollback the observer never runs; and the post-commit reload is itself failure-safe (a failed reload keeps
 * the previous snapshot live rather than publishing a bad one).
 */
@DeclareRoles("deputy")
@RolesAllowed("deputy")
@Transactional
@Path("/administration/emotions")
public class EmotionsRestService
{
  private static final Logger LOGGER = Logger.getLogger(EmotionsRestService.class.getName());

  @PersistenceContext(unitName = "karchangamePU")
  private EntityManager em;

  @Inject
  private LogService logService;

  /** Fired after a mutation; observed AFTER_SUCCESS so the runtime snapshot reloads only on commit. */
  @Inject
  private Event<EmoteVocabularyChanged> vocabularyChanged;

  @Context
  private SecurityContext sc;

  @POST
  @Consumes(MediaType.APPLICATION_JSON)
  public String create(String json)
  {
    AdminEmotion dto = AdminEmotion.fromJson(json);
    final String name = sc.getUserPrincipal().getName();
    Admin admin = em.find(Admin.class, name);
    validate(name, dto);
    if (em.find(Emotion.class, dto.name) != null)
    {
      throw new MudWebException(name, "Emotion '" + dto.name + "' already exists.", Response.Status.PRECONDITION_FAILED);
    }
    Emotion entity = new Emotion(dto.name, dto.firstPersonPhrase, dto.thirdPersonPhrase, dto.targeted);
    ValidationUtils.checkValidation(name, entity);
    em.persist(entity);
    logService.writeDeputyLog(admin, "New emotion '" + dto.name + "' created.");
    vocabularyChanged.fire(new EmoteVocabularyChanged());
    return entity.getName();
  }

  @PUT
  @Path("{id}")
  @Consumes(MediaType.APPLICATION_JSON)
  public void edit(@PathParam("id") String id, String json)
  {
    AdminEmotion dto = AdminEmotion.fromJson(json);
    final String name = sc.getUserPrincipal().getName();
    if (!id.equals(dto.name))
    {
      throw new MudWebException(name, "Emotion ids do not match.", Response.Status.BAD_REQUEST);
    }
    validate(name, dto);
    Emotion entity = em.find(Emotion.class, id);
    if (entity == null)
    {
      throw new MudWebException(name, "Emotion '" + id + "' not found.", Response.Status.NOT_FOUND);
    }
    entity.setFirstPersonPhrase(dto.firstPersonPhrase);
    entity.setThirdPersonPhrase(dto.thirdPersonPhrase);
    entity.setTargeted(dto.targeted);
    ValidationUtils.checkValidation(name, entity);
    logService.writeDeputyLog(em.find(Admin.class, name), "Emotion '" + id + "' updated.");
    vocabularyChanged.fire(new EmoteVocabularyChanged());
  }

  @DELETE
  @Path("{id}")
  public void remove(@PathParam("id") String id)
  {
    final String name = sc.getUserPrincipal().getName();
    Emotion entity = em.find(Emotion.class, id);
    if (entity == null)
    {
      throw new MudWebException(name, "Emotion '" + id + "' not found.", Response.Status.NOT_FOUND);
    }
    em.remove(entity);
    logService.writeDeputyLog(em.find(Admin.class, name), "Emotion '" + id + "' deleted.");
    vocabularyChanged.fire(new EmoteVocabularyChanged());
  }

  @GET
  @Path("{id}")
  @Produces(MediaType.APPLICATION_JSON)
  public String find(@PathParam("id") String id)
  {
    final String name = sc.getUserPrincipal().getName();
    Emotion entity = em.find(Emotion.class, id);
    if (entity == null)
    {
      throw new MudWebException(name, "Emotion '" + id + "' not found.", Response.Status.NOT_FOUND);
    }
    return new AdminEmotion(entity).toJson();
  }

  @GET
  @Produces(MediaType.APPLICATION_JSON)
  public Response findAll(@Context UriInfo info)
  {
    return Response.ok(StreamerHelper.getStream(em, AdminEmotion.GET_QUERY)).build();
  }

  @GET
  @Path("count")
  @Produces("text/plain")
  public String count(@Context UriInfo info)
  {
    return String.valueOf(em.createNamedQuery("Emotion.countAll").getSingleResult());
  }

  /** Reject blank identity/phrases before any mutation, so a failed create/edit never triggers a reload. */
  private void validate(String actor, AdminEmotion dto)
  {
    if (dto.name == null || dto.name.isBlank())
    {
      throw new MudWebException(actor, "An emotion needs a name (the typed verb).", Response.Status.BAD_REQUEST);
    }
    if (dto.firstPersonPhrase == null || dto.firstPersonPhrase.isBlank()
      || dto.thirdPersonPhrase == null || dto.thirdPersonPhrase.isBlank())
    {
      throw new MudWebException(actor, "An emotion needs a first-person and a third-person phrase.", Response.Status.BAD_REQUEST);
    }
  }
}
