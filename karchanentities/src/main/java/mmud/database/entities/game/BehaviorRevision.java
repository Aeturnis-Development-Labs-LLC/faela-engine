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

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

import jakarta.persistence.Basic;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Lob;
import jakarta.persistence.NamedQuery;
import jakarta.persistence.Table;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * An immutable, attributed snapshot of a Behavior's (Method's) source at one saved version. Every
 * successful create/edit writes a new row for the <i>incoming</i> source (including the very first
 * version), and {@link Method#getCurrentRevisionId()} points at the current one — so any revision can be
 * referenced (a future published-revision pointer) without first being superseded. Rows are never
 * rewritten; this is the Behavior authoring audit trail and diff source.
 *
 * @author maartenl
 */
@Entity
@Table(name = "mm_method_revisions")
@NamedQuery(name = "BehaviorRevision.findByName",
  query = "SELECT r FROM BehaviorRevision r WHERE r.behaviorName = :name order by r.version desc")
public class BehaviorRevision implements Serializable
{

  @Serial
  private static final long serialVersionUID = 1L;

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  @Basic(optional = false)
  @Column(name = "id")
  private Long id;

  @Basic(optional = false)
  @NotNull
  @Size(min = 1, max = 52)
  @Column(name = "behavior_name")
  private String behaviorName;

  @Min(1)
  @Basic(optional = false)
  @NotNull
  @Column(name = "version")
  private BigDecimal version;

  @Basic(optional = false)
  @NotNull
  @Lob
  @Size(min = 1, max = 65535)
  @Column(name = "source")
  private String source;

  @Basic(optional = false)
  @NotNull
  @Size(min = 1, max = 52)
  @Column(name = "author")
  private String author;

  @Basic(optional = false)
  @NotNull
  @Column(name = "created_at")
  private LocalDateTime createdAt;

  public BehaviorRevision()
  {
    // ORM needs a default no-args constructor.
  }

  public BehaviorRevision(String behaviorName, BigDecimal version, String source, String author, LocalDateTime createdAt)
  {
    this.behaviorName = behaviorName;
    this.version = version;
    this.source = source;
    this.author = author;
    this.createdAt = createdAt;
  }

  public Long getId()
  {
    return id;
  }

  public String getBehaviorName()
  {
    return behaviorName;
  }

  public BigDecimal getVersion()
  {
    return version;
  }

  public String getSource()
  {
    return source;
  }

  public String getAuthor()
  {
    return author;
  }

  public LocalDateTime getCreatedAt()
  {
    return createdAt;
  }

  @Override
  public int hashCode()
  {
    return id != null ? id.hashCode() : 0;
  }

  @Override
  public boolean equals(Object object)
  {
    if (!(object instanceof BehaviorRevision other))
    {
      return false;
    }
    return (this.id != null || other.id == null) && (this.id == null || this.id.equals(other.id));
  }

  @Override
  public String toString()
  {
    return "mmud.database.entities.game.BehaviorRevision[ id=" + id + " ]";
  }
}
