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
package mmud.database.entities.game;

import java.io.Serializable;

import jakarta.persistence.Basic;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.NamedQuery;
import jakarta.persistence.Table;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * An adverb in the world's vocabulary (ADR-0003 Phase 1), e.g. "evilly" / "warmly" — the manner a gesture can
 * be performed. The table is engine mechanism (R-pack); the rows are World content (replaces
 * {@code constants.Adverbs}).
 */
@Entity
@Table(name = "mm_adverbs")
@NamedQuery(name = "Adverb.findAll", query = "SELECT a FROM Adverb a ORDER BY a.name")
@NamedQuery(name = "Adverb.countAll", query = "SELECT count(a) FROM Adverb a")
public class Adverb implements Serializable
{
  @Id
  @Basic(optional = false)
  @NotNull
  @Size(min = 1, max = 32)
  @Column(name = "name")
  private String name;

  public Adverb()
  {
  }

  public Adverb(String name)
  {
    this.name = name;
  }

  public String getName()
  {
    return name;
  }

  public void setName(String name)
  {
    this.name = name;
  }
}
