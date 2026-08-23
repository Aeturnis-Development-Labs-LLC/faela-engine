/*
 * Copyright (C) 2026 Faela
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
package mmud.security;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Marks a JAX-RS resource method (or class) as exempt from {@link CsrfProtectionFilter}.
 * <p>
 * Use only for mutating endpoints that are reachable BEFORE a session exists — and therefore before
 * an {@code XSRF-TOKEN} cookie could have been issued — where CSRF protection is both impossible
 * (no token to double-submit) and low value (no victim session to abuse). The player-registration
 * endpoint is the sole current use: it is {@code @PermitAll} and creates a brand-new account from
 * attacker-supplied data, so a forged request harms no existing user.
 */
@Target({ElementType.METHOD, ElementType.TYPE})
@Retention(RetentionPolicy.RUNTIME)
public @interface CsrfExempt
{
}
