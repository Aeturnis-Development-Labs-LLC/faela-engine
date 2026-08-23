/*
 * Copyright (C) 2026 Aeturnis Development Labs LLC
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

import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;

import jakarta.json.bind.adapter.JsonbAdapter;

/**
 * Deserializes {@link LocalDateTime} leniently.
 *
 * <p>The default Yasson binding for {@code LocalDateTime} only accepts the zoneless ISO form
 * ({@code 2018-03-12T13:12:40}) and rejects anything carrying an offset. A JavaScript
 * {@code Date} serialized by an Angular form always carries the {@code Z} (Zulu) offset —
 * {@code 2026-08-15T03:12:16.149Z} — so the admin "characters" screen produced a
 * {@code 400 "Malformed data."} whenever a timestamp field was posted (issue #314). This was
 * most visible on bots/shopkeepers: admins create NPCs (players self-register) and a bot's
 * {@code lastlogin} is null, so the form's {@code new Date()} fallback shipped a {@code Z}-form
 * value that the server could not bind.</p>
 *
 * <p>This adapter accepts both forms on the way in, and emits the zoneless ISO form on the way
 * out (matching what the client already expects).</p>
 */
public class LenientLocalDateTimeAdapter implements JsonbAdapter<LocalDateTime, String>
{
  @Override
  public String adaptToJson(LocalDateTime obj)
  {
    return obj == null ? null : obj.format(DateTimeFormatter.ISO_LOCAL_DATE_TIME);
  }

  @Override
  public LocalDateTime adaptFromJson(String text)
  {
    if (text == null || text.isBlank())
    {
      return null;
    }
    try
    {
      return LocalDateTime.parse(text);
    } catch (DateTimeParseException notZoneless)
    {
      // e.g. a JavaScript Date: "2026-08-15T03:12:16.149Z", or any explicit offset.
      return OffsetDateTime.parse(text).toLocalDateTime();
    }
  }
}
