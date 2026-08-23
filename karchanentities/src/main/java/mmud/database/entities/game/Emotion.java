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
 * An emote gesture in the world's vocabulary (ADR-0003 Phase 1). Command identity ({@code name}, the typed
 * verb / lookup key) is a <b>different concept</b> from the rendered language: the first-person phrase
 * ({@code firstPersonPhrase}, e.g. "smile" / "drop a curtsey") and the third-person phrase
 * ({@code thirdPersonPhrase}, e.g. "smiles" / "drops a curtsey"). For most gestures the first-person phrase
 * equals the name; the special ones (curtsey, eyebrow) differ, which is why they now fold onto the generic
 * mechanism with identical output. The <i>table</i> is the engine's emote mechanism (R-pack); the <i>rows</i>
 * are World content (replaces {@code constants.Emotions}).
 */
@Entity
@Table(name = "mm_emotions")
@NamedQuery(name = "Emotion.findAll", query = "SELECT e FROM Emotion e ORDER BY e.name")
@NamedQuery(name = "Emotion.findByTargeted", query = "SELECT e FROM Emotion e WHERE e.targeted = :targeted ORDER BY e.name")
@NamedQuery(name = "Emotion.countAll", query = "SELECT count(e) FROM Emotion e")
public class Emotion implements Serializable
{
  @Id
  @Basic(optional = false)
  @NotNull
  @Size(min = 1, max = 32)
  @Column(name = "name")
  private String name;

  @Basic(optional = false)
  @NotNull
  @Size(min = 1, max = 64)
  @Column(name = "first_person_phrase")
  private String firstPersonPhrase;

  @Basic(optional = false)
  @NotNull
  @Size(min = 1, max = 64)
  @Column(name = "third_person_phrase")
  private String thirdPersonPhrase;

  @Basic(optional = false)
  @NotNull
  @Column(name = "targeted")
  private boolean targeted;

  public Emotion()
  {
  }

  public Emotion(String name, String firstPersonPhrase, String thirdPersonPhrase, boolean targeted)
  {
    this.name = name;
    this.firstPersonPhrase = firstPersonPhrase;
    this.thirdPersonPhrase = thirdPersonPhrase;
    this.targeted = targeted;
  }

  public String getName()
  {
    return name;
  }

  public void setName(String name)
  {
    this.name = name;
  }

  /** The first-person rendered phrase, e.g. "smile" / "drop a curtsey" (usually equals {@code name}). */
  public String getFirstPersonPhrase()
  {
    return firstPersonPhrase;
  }

  public void setFirstPersonPhrase(String firstPersonPhrase)
  {
    this.firstPersonPhrase = firstPersonPhrase;
  }

  /** The third-person rendered phrase, e.g. "smiles" / "drops a curtsey". */
  public String getThirdPersonPhrase()
  {
    return thirdPersonPhrase;
  }

  public void setThirdPersonPhrase(String thirdPersonPhrase)
  {
    this.thirdPersonPhrase = thirdPersonPhrase;
  }

  /** True if the gesture requires a target (e.g. "hug"), false if standalone (e.g. "agree"). */
  public boolean isTargeted()
  {
    return targeted;
  }

  public void setTargeted(boolean targeted)
  {
    this.targeted = targeted;
  }
}
