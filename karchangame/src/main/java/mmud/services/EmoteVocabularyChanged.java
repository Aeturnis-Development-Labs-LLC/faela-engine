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
package mmud.services;

/**
 * CDI event fired by a deputy vocabulary mutation (create/edit/delete of an emotion or adverb). It is
 * observed <b>only after the mutating transaction commits</b> ({@code TransactionPhase.AFTER_SUCCESS}), so the
 * runtime vocabulary snapshot is never republished from uncommitted state (ADR-0003 Phase 1). Firing it inside
 * the transaction is safe: on rollback the observer simply never runs.
 */
public final class EmoteVocabularyChanged
{
}
