/*
 * Copyright (C) 2019 maartenl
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
package mmud.rest.webentities.admin;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import mmud.JsonUtils;
import mmud.database.entities.game.BehaviorRevision;

/**
 * A Behavior source revision for the Studio's History tab (diff/compare). Exposes the full source.
 */
public class AdminBehaviorRevision
{
  public Long id;
  public String behaviorName;
  public BigDecimal version;
  public String source;
  public String author;
  public LocalDateTime createdAt;

  public AdminBehaviorRevision()
  {
  }

  public AdminBehaviorRevision(BehaviorRevision revision)
  {
    id = revision.getId();
    behaviorName = revision.getBehaviorName();
    version = revision.getVersion();
    source = revision.getSource();
    author = revision.getAuthor();
    createdAt = revision.getCreatedAt();
  }

  public String toJson()
  {
    return JsonUtils.toJson(this);
  }
}
