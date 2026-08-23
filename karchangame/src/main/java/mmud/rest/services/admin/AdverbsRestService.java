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
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.core.SecurityContext;
import jakarta.ws.rs.core.UriInfo;
import mmud.database.entities.game.Admin;
import mmud.database.entities.game.Adverb;
import mmud.exceptions.MudWebException;
import mmud.rest.webentities.admin.AdminAdverb;
import mmud.services.EmoteVocabularyChanged;
import mmud.services.LogService;

/**
 * Deputy CRUD for the adverb vocabulary (ADR-0003 Phase 1). Adverbs are authored World data; a mutation fires
 * an {@link EmoteVocabularyChanged} event observed <b>after commit</b> ({@code AFTER_SUCCESS}), so the runtime
 * reflects committed state (no rebuild). There is no edit — an adverb is only a name, so a rename is a
 * delete + create.
 */
@DeclareRoles("deputy")
@RolesAllowed("deputy")
@Transactional
@Path("/administration/adverbs")
public class AdverbsRestService
{
  private static final Logger LOGGER = Logger.getLogger(AdverbsRestService.class.getName());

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
    AdminAdverb dto = AdminAdverb.fromJson(json);
    final String name = sc.getUserPrincipal().getName();
    if (dto.name == null || dto.name.isBlank())
    {
      throw new MudWebException(name, "An adverb needs a name.", Response.Status.BAD_REQUEST);
    }
    if (em.find(Adverb.class, dto.name) != null)
    {
      throw new MudWebException(name, "Adverb '" + dto.name + "' already exists.", Response.Status.PRECONDITION_FAILED);
    }
    Adverb entity = new Adverb(dto.name);
    ValidationUtils.checkValidation(name, entity);
    em.persist(entity);
    logService.writeDeputyLog(em.find(Admin.class, name), "New adverb '" + dto.name + "' created.");
    vocabularyChanged.fire(new EmoteVocabularyChanged());
    return entity.getName();
  }

  @DELETE
  @Path("{id}")
  public void remove(@PathParam("id") String id)
  {
    final String name = sc.getUserPrincipal().getName();
    Adverb entity = em.find(Adverb.class, id);
    if (entity == null)
    {
      throw new MudWebException(name, "Adverb '" + id + "' not found.", Response.Status.NOT_FOUND);
    }
    em.remove(entity);
    logService.writeDeputyLog(em.find(Admin.class, name), "Adverb '" + id + "' deleted.");
    vocabularyChanged.fire(new EmoteVocabularyChanged());
  }

  @GET
  @Path("{id}")
  @Produces(MediaType.APPLICATION_JSON)
  public String find(@PathParam("id") String id)
  {
    final String name = sc.getUserPrincipal().getName();
    Adverb entity = em.find(Adverb.class, id);
    if (entity == null)
    {
      throw new MudWebException(name, "Adverb '" + id + "' not found.", Response.Status.NOT_FOUND);
    }
    return new AdminAdverb(entity).toJson();
  }

  @GET
  @Produces(MediaType.APPLICATION_JSON)
  public Response findAll(@Context UriInfo info)
  {
    return Response.ok(StreamerHelper.getStream(em, AdminAdverb.GET_QUERY)).build();
  }

  @GET
  @Path("count")
  @Produces("text/plain")
  public String count(@Context UriInfo info)
  {
    return String.valueOf(em.createNamedQuery("Adverb.countAll").getSingleResult());
  }
}
