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
package mmud.testing.tests.scripting;

import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.Arrays;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;

/**
 * Computes the JS-visible public surface of a scripting API class — the set of public declared methods
 * a deputy script can call on it. The Behavior-Studio API-parity gate uses this to fix the production
 * scripting surface as a baseline now, and (in the sandbox phase) to assert every {@code Sandbox*}
 * double exposes the <b>same</b> surface as its production counterpart, so the two cannot silently
 * diverge — a missing sandbox method would otherwise let a Studio test-run behave unlike production.
 *
 * <p>{@link #of(Class)} is signature-level (method name + parameter simple-type names → arity and
 * parameter shape); {@link #names(Class)} is name-only, for looser assertions. These two omit return types.
 *
 * <p>{@link #parity(Class)} (ADR-0002 §6.1) is the stronger, sandbox-facing view: it includes the
 * <b>return shape</b> and <b>canonicalises the {@code Sandbox} type-name prefix</b> on every parameter and
 * return type, so a {@code Sandbox*} double that returns more doubles ({@code SandboxRoom getRoom()}) reads
 * as equal to its production counterpart ({@code Room getRoom()}) while a double returning some wrong shape
 * does not. This is what the sandbox structural-parity gate compares, per double against its production
 * class.
 */
public final class ScriptApiSurface
{

  private ScriptApiSurface()
  {
    // static helper
  }

  /**
   * Public method signatures as {@code returnType name(ParamType,ParamType)}, with every parameter and
   * return type canonicalised by stripping a leading {@code Sandbox} type-name prefix (ADR-0002 §6.1), so
   * a double's surface can be compared shape-for-shape against its production counterpart. Sorted.
   */
  public static Set<String> parity(Class<?> clazz)
  {
    return Arrays.stream(clazz.getDeclaredMethods())
      .filter(m -> Modifier.isPublic(m.getModifiers()))
      .map(ScriptApiSurface::paritySignature)
      .collect(Collectors.toCollection(TreeSet::new));
  }

  private static String paritySignature(Method method)
  {
    String params = Arrays.stream(method.getParameterTypes())
      .map(ScriptApiSurface::canonical)
      .collect(Collectors.joining(","));
    return canonical(method.getReturnType()) + " " + method.getName() + "(" + params + ")";
  }

  /**
   * The simple type name with a leading {@code Sandbox} prefix folded away, array-aware:
   * {@code SandboxItem[]} → {@code Item[]}, {@code SandboxRoom} → {@code Room}, {@code String} → {@code String}.
   */
  static String canonical(Class<?> type)
  {
    if (type.isArray())
    {
      return canonical(type.getComponentType()) + "[]";
    }
    String simple = type.getSimpleName();
    return simple.startsWith("Sandbox") ? simple.substring("Sandbox".length()) : simple;
  }

  /** Public method signatures as {@code name(ParamType,ParamType)}, sorted. */
  public static Set<String> of(Class<?> clazz)
  {
    return Arrays.stream(clazz.getDeclaredMethods())
      .filter(m -> Modifier.isPublic(m.getModifiers()))
      .map(ScriptApiSurface::signature)
      .collect(Collectors.toCollection(TreeSet::new));
  }

  /** Public method names only, sorted. */
  public static Set<String> names(Class<?> clazz)
  {
    return Arrays.stream(clazz.getDeclaredMethods())
      .filter(m -> Modifier.isPublic(m.getModifiers()))
      .map(Method::getName)
      .collect(Collectors.toCollection(TreeSet::new));
  }

  private static String signature(Method method)
  {
    String params = Arrays.stream(method.getParameterTypes())
      .map(Class::getSimpleName)
      .collect(Collectors.joining(","));
    return method.getName() + "(" + params + ")";
  }
}
