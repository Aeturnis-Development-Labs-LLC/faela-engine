package org.karchan;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.StringWriter;
import java.util.HashMap;
import java.util.Map;

import freemarker.cache.ClassTemplateLoader;
import freemarker.core.HTMLOutputFormat;
import freemarker.template.Configuration;

import org.testng.annotations.Test;

/**
 * M11 Track A3 / ADR-0004 Inv. 8b: the website war carries a neutral ENGINE SHELL on its classpath so a
 * deployment with no site corpus mounted still answers every route — the front page explains the state, an
 * unknown route renders the not-found page — instead of throwing {@code TemplateNotFoundException} into a 500.
 * The shell must be brand-free: no theme, no world text, no Tier-W markers.
 */
public class EngineShellTemplatesTest
{
  private static Configuration shellOnly()
  {
    Configuration cfg = new Configuration(Configuration.VERSION_2_3_27);
    cfg.setOutputFormat(HTMLOutputFormat.INSTANCE);
    cfg.setTemplateLoader(new ClassTemplateLoader(Freemarker.class, "/engine-shell"));
    cfg.setDefaultEncoding("UTF-8");
    cfg.setLocalizedLookup(false);
    return cfg;
  }

  private static String render(String name, Map<String, Object> model) throws Exception
  {
    StringWriter out = new StringWriter();
    shellOnly().getTemplate(name).process(model, out);
    return out.toString();
  }

  @Test
  public void theShellRendersAFrontPageAndANotFoundPageWithAMinimalModel() throws Exception
  {
    Map<String, Object> model = new HashMap<>();
    model.put("url", "/nowhere.html");

    String front = render("header", model) + render("index", model) + render("footer", model);
    assertThat(front).contains("<!doctype html>").contains("no public site presentation mounted")
      .contains("/faela-game/resources/public/worldstatus").contains("</html>");

    String missing = render("header", model) + render("notFound", model) + render("footer", model);
    assertThat(missing).contains("Nothing is recorded at this address").contains("/nowhere.html");
  }

  @Test
  public void theShellIsBrandFree() throws Exception
  {
    Map<String, Object> model = new HashMap<>();
    model.put("url", "/");
    String all = render("header", model) + render("index", model) + render("notFound", model) + render("footer", model);
    for (String tierW : new String[]{"Wayfarer", "Old Pages", "Karchan", "Hotblack", "Nexus"})
    {
      assertThat(all).as("engine shell must not mention '%s'", tierW).doesNotContain(tierW);
    }
  }
}
