package org.karchan.menus;

import java.util.List;
import java.util.Map;

import jakarta.persistence.EntityManager;
import jakarta.persistence.TypedQuery;

public class PeopleMenu extends Menu
{

  PeopleMenu(String name, String url)
  {
    super(name, url);
  }

  @Override
  public void setDatamodel(EntityManager entityManager, Map<String, Object> root, Map<String, String[]>
    parameters)
  {
    // The Chronicle lists every character (each has a canonical Person: wiki page), not
    // only those with a legacy CharacterInfo sheet. Deities/staff (god > 1) are excluded.
    TypedQuery<String> query = entityManager.createQuery(
      "SELECT p.name FROM User p WHERE p.god <= 1 ORDER BY p.name", String.class);
    List<String> list = query.getResultList();
    root.put("people", list);
  }
}
