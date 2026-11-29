/*
 * Copyright (C) 2026 Philip Helger (www.helger.com)
 * philip[at]helger[dot]com
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *         http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package com.helger.phorm.uploader.servlet;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayOutputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.LinkedHashMap;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.helger.phorm.uploader.config.CApp;
import com.helger.phorm.uploader.repo.TestRepositories;
import com.helger.phorm.uploader.ui.secure.CMenuSecure;
import com.helger.photon.security.mgr.PhotonSecurityManager;
import com.helger.photon.security.user.IUser;
import com.helger.photon.security.user.IUserManager;

/**
 * Tests the German texts of the pages upload, browse, repositories, start and of the public start
 * page. The language is remembered in the session, so every test switches back to English.
 *
 * @author Philip Helger
 */
public final class AreaBilingualPagesTest extends AbstractWebAppTest
{
  private static final String VIEWER_LOGIN = "bilingual-viewer@example.org";
  private static final String PASSWORD = "Test-Passw0rd-1";
  private static final String DE = "&locale=de_DE";
  private static final String EN = "&locale=en_GB";
  private static final String UPLOAD_PAGE = "/secure?menuitem=" + CMenuSecure.MENU_UPLOAD;
  private static final String BROWSE_PAGE = "/secure?menuitem=" + CMenuSecure.MENU_BROWSE;
  private static final String REPOS_PAGE = "/secure?menuitem=" + CMenuSecure.MENU_REPOSITORIES;
  private static final String START_PAGE = "/secure?menuitem=" + CMenuSecure.MENU_START;
  private static final String HASH = "08465f597a5de1145a5b4758bf05e9a52664da0e0ec68137ab4bf2d2a2ffffad";

  @BeforeEach
  public void createUsers ()
  {
    final IUserManager aUserMgr = PhotonSecurityManager.getUserMgr ();
    if (aUserMgr.getUserOfLoginName (VIEWER_LOGIN) == null)
    {
      final IUser aViewer = aUserMgr.createNewUser (VIEWER_LOGIN, VIEWER_LOGIN, PASSWORD, null, null, null, CApp.DEFAULT_LOCALE, null, false);
      assertNotNull (aViewer);
      PhotonSecurityManager.getUserGroupMgr ().assignUserToUserGroup (CApp.USERGROUP_VIEWERS_ID, aViewer.getID ());
    }
  }

  private HttpResponse <String> _postMultipart (final HttpClient aClient,
                                                final String sPath,
                                                final Map <String, String> aFields,
                                                final String sFileName,
                                                final byte [] aFileContent) throws Exception
  {
    final String sBoundary = "----phormtest" + System.nanoTime ();
    final ByteArrayOutputStream aBAOS = new ByteArrayOutputStream ();
    for (final Map.Entry <String, String> aEntry : withNonce (aClient, aFields).entrySet ())
      aBAOS.write (("--" +
                    sBoundary +
                    "\r\nContent-Disposition: form-data; name=\"" +
                    aEntry.getKey () +
                    "\"\r\n\r\n" +
                    aEntry.getValue () +
                    "\r\n").getBytes (StandardCharsets.UTF_8));
    if (sFileName != null)
    {
      aBAOS.write (("--" +
                    sBoundary +
                    "\r\nContent-Disposition: form-data; name=\"file\"; filename=\"" +
                    sFileName +
                    "\"\r\nContent-Type: application/octet-stream\r\n\r\n").getBytes (StandardCharsets.UTF_8));
      aBAOS.write (aFileContent);
      aBAOS.write ("\r\n".getBytes (StandardCharsets.UTF_8));
    }
    aBAOS.write (("--" + sBoundary + "--\r\n").getBytes (StandardCharsets.UTF_8));
    return aClient.send (HttpRequest.newBuilder (URI.create ("http://localhost:" + getPort () + sPath))
                                    .header ("Content-Type", "multipart/form-data; boundary=" + sBoundary)
                                    .POST (HttpRequest.BodyPublishers.ofByteArray (aBAOS.toByteArray ()))
                                    .build (),
                         HttpResponse.BodyHandlers.ofString ());
  }

  private static Map <String, String> _uploadFields (final String sVersion, final String sDo)
  {
    final Map <String, String> ret = new LinkedHashMap <> ();
    ret.put ("repo", WRITABLE_REPOSITORY_ID);
    ret.put ("group", "com.example");
    ret.put ("artifact", "order-xsd");
    ret.put ("version", sVersion);
    ret.put ("do", sDo);
    return ret;
  }

  @Test
  public void testUploadPageInGerman () throws Exception
  {
    final byte [] aXSD = Files.readAllBytes (new java.io.File (TestRepositories.getExampleDir (),
                                                               "example-rules/com/example/order-xsd/1/order-xsd-1.xsd").toPath ());
    final HttpClient aClient = login (CApp.USER_ADMINISTRATOR_LOGINNAME, CApp.USER_ADMINISTRATOR_PASSWORD);

    HttpResponse <String> aResp = get (aClient, UPLOAD_PAGE + DE);
    assertEquals (200, aResp.statusCode ());
    final String sBody = aResp.body ();
    assertTrue (sBody.contains ("Eine Datei in ein Repository hochladen oder nur prüfen"), sBody);
    assertTrue (sBody.contains ("Nur prüfen"));
    assertTrue (sBody.contains ("Group-ID"));
    assertTrue (sBody.contains ("Erwarteter SHA-256"));
    assertTrue (sBody.contains ("Keine Datei ausgewählt"));
    assertTrue (sBody.contains ("Write-once-Archiv"));
    assertFalse (sBody.contains ("Check only"));
    assertFalse (sBody.contains ("Expected SHA-256"));

    // No file
    aResp = _postMultipart (aClient, UPLOAD_PAGE + DE, _uploadFields ("1", "check"), null, null);
    assertTrue (aResp.body ().contains ("Es wurde keine Datei empfangen."), aResp.body ());

    // Check only, nothing is written
    aResp = _postMultipart (aClient, UPLOAD_PAGE + DE, _uploadFields ("991", "check"), "my.xsd", aXSD);
    assertTrue (aResp.body ().contains ("Würde hochgeladen: Nur prüfen: Alle Prüfungen waren erfolgreich, das Artefakt würde hochgeladen"),
                aResp.body ());
    assertTrue (aResp.body ().contains ("Dateiendung: "));
    assertTrue (aResp.body ().contains ("Größe: " + aXSD.length + " Bytes"));

    // Invalid coordinate
    aResp = _postMultipart (aClient, UPLOAD_PAGE + DE, _uploadFields ("latest", "check"), "my.xsd", aXSD);
    assertTrue (aResp.body ().contains ("muss eine statische Version verwenden"), aResp.body ());

    // The same in English
    aResp = _postMultipart (aClient, UPLOAD_PAGE + EN, _uploadFields ("latest", "check"), "my.xsd", aXSD);
    assertTrue (aResp.body ().contains ("must use a static version, not a pseudo version"), aResp.body ());
    assertFalse (aResp.body ().contains ("Es wurde"));
    aResp = _postMultipart (aClient, UPLOAD_PAGE, _uploadFields ("992", "check"), "my.xsd", aXSD);
    assertTrue (aResp.body ().contains ("Would be uploaded: Check only: all checks passed, the artefact would be uploaded"),
                aResp.body ());

    // CSRF error
    aResp = postWithoutNonce (aClient, UPLOAD_PAGE + DE, "do=check");
    assertTrue (aResp.body ().contains ("Das Sicherheitstoken der Anfrage fehlt, ist ungültig oder abgelaufen."),
                aResp.body ());
    forgetNonce (aClient);
    aResp = postWithoutNonce (aClient, UPLOAD_PAGE + EN, "do=check");
    assertTrue (aResp.body ().contains ("The security token of the request is missing, invalid or expired."),
                aResp.body ());
    forgetNonce (aClient);
  }

  @Test
  public void testBrowsePageInGerman () throws Exception
  {
    final HttpClient aClient = login (VIEWER_LOGIN, PASSWORD);

    HttpResponse <String> aResp = get (aClient, BROWSE_PAGE + DE);
    assertEquals (200, aResp.statusCode ());
    assertTrue (aResp.body ().contains ("Gruppen der obersten Ebene"), aResp.body ());
    assertTrue (aResp.body ().contains ("Die Versionen eines Artefakts anzeigen (wie"));
    assertTrue (aResp.body ().contains ("Ein Artefakt nachschlagen"));
    assertFalse (aResp.body ().contains ("Top level groups"));

    aResp = get (aClient, BROWSE_PAGE + "&repo=example-rules&group=com.example");
    assertTrue (aResp.body ().contains ("Artefakt: "));

    aResp = get (aClient, BROWSE_PAGE + "&repo=example-rules&group=com.example&artifact=order");
    assertTrue (aResp.body ().contains ("Versionen von"));
    assertTrue (aResp.body ().contains ("neuestes Release"));
    assertTrue (aResp.body ().contains ("Nachschlagen"));

    aResp = get (aClient, BROWSE_PAGE + "&repo=example-rules&group=com.example&artifact=nothing");
    assertTrue (aResp.body ().contains ("enthält keine Version von"));

    aResp = get (aClient, BROWSE_PAGE + "&repo=example-rules&coordinate=com.example:order:1&ext=.ves");
    assertTrue (aResp.body ().contains (HASH));
    assertTrue (aResp.body ().contains ("SHA-256 (gespeichert)"));
    assertTrue (aResp.body ().contains ("Vorhanden"));
    assertTrue (aResp.body ().contains ("Release (nur einmal beschreibbar)"));

    aResp = get (aClient, BROWSE_PAGE + "&repo=example-rules&coordinate=nonsense&ext=.ves");
    assertTrue (aResp.body ().contains ("ist keine gültige Koordinate"));

    aResp = get (aClient, BROWSE_PAGE + EN);
    assertTrue (aResp.body ().contains ("Top level groups"));
    assertFalse (aResp.body ().contains ("Gruppen der obersten Ebene"));
  }

  @Test
  public void testRepositoriesPageInGerman () throws Exception
  {
    final HttpClient aClient = login (VIEWER_LOGIN, PASSWORD);

    HttpResponse <String> aResp = get (aClient, REPOS_PAGE + DE);
    assertEquals (200, aResp.statusCode ());
    assertTrue (aResp.body ().contains ("Repository-Konfigurationsdatei: "), aResp.body ());
    assertTrue (aResp.body ().contains ("Beschreibbar"));
    assertTrue (aResp.body ().contains ("(schreibgeschützt)"));
    assertTrue (aResp.body ().contains ("Meldungen"));
    assertFalse (aResp.body ().contains ("Repository configuration file"));

    aResp = post (aClient, REPOS_PAGE, "action=probe&repo=example-rules");
    assertTrue (aResp.body ().contains ("Test des Repositorys"), aResp.body ());
    assertTrue (aResp.body ().contains ("Das Gesamtinhaltsverzeichnis wurde gelesen."));
    aResp = post (aClient, REPOS_PAGE, "action=probe&repo=unknown");
    assertTrue (aResp.body ().contains ("Das zu testende Repository existiert nicht."));

    // A forged reload request is refused
    aResp = post (aClient, REPOS_PAGE, "action=perform");
    assertTrue (aResp.body ().contains ("Nur Administratoren können die Repository-Konfiguration neu laden."));

    aResp = get (aClient, REPOS_PAGE + EN);
    assertTrue (aResp.body ().contains ("Repository configuration file: "));
  }

  @Test
  public void testAdministratorReloadInGerman () throws Exception
  {
    final HttpClient aClient = login (CApp.USER_ADMINISTRATOR_LOGINNAME, CApp.USER_ADMINISTRATOR_PASSWORD);

    HttpResponse <String> aResp = get (aClient, REPOS_PAGE + DE);
    assertTrue (aResp.body ().contains ("Repository-Konfiguration neu laden"), aResp.body ());
    aResp = post (aClient, REPOS_PAGE, "action=perform");
    assertTrue (aResp.body ().contains ("Die Repository-Konfiguration wurde neu geladen: 2 Repositories."),
                aResp.body ());

    aResp = get (aClient, REPOS_PAGE + EN);
    assertTrue (aResp.body ().contains ("Reload the repository configuration"));
  }

  @Test
  public void testStartPageAndMenuInGerman () throws Exception
  {
    final HttpClient aClient = login (CApp.USER_ADMINISTRATOR_LOGINNAME, CApp.USER_ADMINISTRATOR_PASSWORD);

    HttpResponse <String> aResp = get (aClient, START_PAGE + DE);
    assertEquals (200, aResp.statusCode ());
    final String sBody = aResp.body ();
    assertTrue (sBody.contains ("Willkommen beim phorm-uploader."), sBody);
    // The menu
    assertTrue (sBody.contains ("Hochladen"));
    assertTrue (sBody.contains ("Durchsuchen"));
    assertTrue (sBody.contains ("Konto"));
    assertFalse (sBody.contains ("Welcome to the phorm-uploader"));

    aResp = get (aClient, START_PAGE + EN);
    assertTrue (aResp.body ().contains ("Welcome to the phorm-uploader."));
    assertTrue (aResp.body ().contains ("Account"));
    assertFalse (aResp.body ().contains ("Willkommen"));
  }

  @Test
  public void testPublicPageInGerman () throws Exception
  {
    final HttpClient aClient = createClient ();
    HttpResponse <String> aResp = get (aClient, "/public?locale=de_DE");
    assertEquals (200, aResp.statusCode ());
    assertTrue (aResp.body ().contains ("Alles erfordert eine Anmeldung."), aResp.body ());
    assertTrue (aResp.body ().contains ("Überwachung ohne Anmeldung"));
    assertTrue (aResp.body ().contains ("Anmelden"));
    assertTrue (aResp.body ().contains ("locale=en_GB"));

    aResp = get (aClient, "/public?locale=en_GB");
    assertTrue (aResp.body ().contains ("Everything requires a login."));
    assertTrue (aResp.body ().contains ("Monitoring without login"));
    assertFalse (aResp.body ().contains ("Alles erfordert"));
  }
}
