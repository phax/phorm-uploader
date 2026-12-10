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
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.helger.diver.api.coord.DVRCoordinate;
import com.helger.diver.repo.RepoStorageKeyOfArtefact;
import com.helger.datetime.format.PDTToString;
import com.helger.phorm.uploader.config.CApp;
import com.helger.phorm.uploader.repo.RepositoryRegistry;
import com.helger.photon.security.mgr.PhotonSecurityManager;
import com.helger.photon.security.user.IUser;
import com.helger.photon.security.user.IUserManager;

/**
 * Tests the page "Publish Schematron / XSLT": access control and the complete wizard (check, publish) with real
 * multipart uploads into the writable repository of the web tests.
 *
 * @author Philip Helger
 */
public final class SchematronWizardPageTest extends AbstractWebAppTest
{
  private static final String VIEWER_LOGIN = "wzsviewer@example.org";
  private static final String UPLOADER_LOGIN = "wzsuploader@example.org";
  private static final String PASSWORD = "Test-Passw0rd-1";

  private static final String WIZARD_PAGE = "/secure?menuitem=publish_schematron";

  /** Text that is only contained in a page of a logged in user */
  private static final String LOGGED_IN_TEXT = "Logged in as";
  /** Text that is contained in the login screen */
  private static final String LOGIN_SCREEN_TEXT = "validate-login-credentials";
  /** Text of the wizard form */
  private static final String WIZARD_FORM_TEXT = "The VES is generated and uploaded after the file";

  private static final String SCH = "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n" +
                                    "<schema xmlns=\"http://purl.oclc.org/dsdl/schematron\" queryBinding=\"xslt2\">\n" +
                                    "  <ns prefix=\"o\" uri=\"urn:example:order\"/>\n" +
                                    "  <pattern><rule context=\"/o:order\"><assert test=\"o:id\">An order needs an id</assert></rule></pattern>\n" +
                                    "</schema>\n";

  private byte [] m_aSCH;

  @BeforeEach
  public void createUsers () throws Exception
  {
    final IUserManager aUserMgr = PhotonSecurityManager.getUserMgr ();
    if (aUserMgr.getUserOfLoginName (VIEWER_LOGIN) == null)
    {
      final IUser aViewer = aUserMgr.createNewUser (VIEWER_LOGIN,
                                                    VIEWER_LOGIN,
                                                    PASSWORD,
                                                    null,
                                                    null,
                                                    null,
                                                    CApp.DEFAULT_LOCALE,
                                                    null,
                                                    false);
      assertNotNull (aViewer);
      PhotonSecurityManager.getUserGroupMgr ().assignUserToUserGroup (CApp.USERGROUP_VIEWERS_ID, aViewer.getID ());
    }
    if (aUserMgr.getUserOfLoginName (UPLOADER_LOGIN) == null)
    {
      final IUser aUploader = aUserMgr.createNewUser (UPLOADER_LOGIN,
                                                      UPLOADER_LOGIN,
                                                      PASSWORD,
                                                      null,
                                                      null,
                                                      null,
                                                      CApp.DEFAULT_LOCALE,
                                                      null,
                                                      false);
      assertNotNull (aUploader);
      PhotonSecurityManager.getUserGroupMgr ().assignUserToUserGroup (CApp.USERGROUP_UPLOADERS_ID, aUploader.getID ());
      PhotonSecurityManager.getUserGroupMgr ().assignUserToUserGroup (CApp.USERGROUP_PUBLISHERS_ID, aUploader.getID ());
    }
    m_aSCH = SCH.getBytes (StandardCharsets.UTF_8);
  }

  private HttpResponse <String> _postMultipart (final HttpClient aClient,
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
    return aClient.send (HttpRequest.newBuilder (URI.create ("http://localhost:" + getPort () + WIZARD_PAGE))
                                    .header ("Content-Type", "multipart/form-data; boundary=" + sBoundary)
                                    .POST (HttpRequest.BodyPublishers.ofByteArray (aBAOS.toByteArray ()))
                                    .build (),
                         HttpResponse.BodyHandlers.ofString ());
  }

  private static Map <String, String> _fields (final String sArtifact, final String sVersion, final String sDo)
  {
    final Map <String, String> ret = new LinkedHashMap <> ();
    ret.put ("repo", WRITABLE_REPOSITORY_ID);
    ret.put ("group", "com.example");
    ret.put ("artifact", sArtifact);
    ret.put ("version", sVersion);
    ret.put ("name", "Wizard " + sArtifact);
    ret.put ("do", sDo);
    return ret;
  }

  private static boolean _exists (final String sCoordinate, final String sExt)
  {
    try
    {
      return RepositoryRegistry.getInstance ()
                               .withReadAccess (WRITABLE_REPOSITORY_ID,
                                                aEntry -> Boolean.valueOf (aEntry.getStorage ()
                                                                                 .getRepoStorage ()
                                                                                 .exists (RepoStorageKeyOfArtefact.of (DVRCoordinate.parseOrNull (sCoordinate),
                                                                                                                       sExt))))
                               .booleanValue ();
    }
    catch (final Exception ex)
    {
      throw new IllegalStateException (ex);
    }
  }

  private static byte [] _zip (final String... aNamesAndContents) throws Exception
  {
    final ByteArrayOutputStream aBAOS = new ByteArrayOutputStream ();
    try (final ZipOutputStream aZOS = new ZipOutputStream (aBAOS))
    {
      for (int i = 0; i < aNamesAndContents.length; i += 2)
      {
        aZOS.putNextEntry (new ZipEntry (aNamesAndContents[i]));
        aZOS.write (aNamesAndContents[i + 1].getBytes (StandardCharsets.UTF_8));
        aZOS.closeEntry ();
      }
    }
    return aBAOS.toByteArray ();
  }

  @Test
  public void testAnonymousCannotUseTheWizard () throws Exception
  {
    final HttpClient aClient = createClient ();
    HttpResponse <String> aResp = get (aClient, WIZARD_PAGE);
    assertTrue (aResp.body ().contains (LOGIN_SCREEN_TEXT));
    assertFalse (aResp.body ().contains (WIZARD_FORM_TEXT));

    aResp = _postMultipart (aClient, _fields ("wzsanon", "1.0.0", "check"), "my.sch", m_aSCH);
    assertTrue (aResp.body ().contains (LOGIN_SCREEN_TEXT));
    aResp = _postMultipart (aClient, _fields ("wzsanon", "1.0.0", "publish"), "my.sch", m_aSCH);
    assertTrue (aResp.body ().contains (LOGIN_SCREEN_TEXT));
    assertFalse (_exists ("com.example:wzsanon:1.0.0", ".ves"));
    assertFalse (_exists ("com.example:wzsanon-sch:1.0.0", ".sch"));
  }

  @Test
  public void testViewerCannotUseTheWizard () throws Exception
  {
    final HttpClient aClient = login (VIEWER_LOGIN, PASSWORD);
    HttpResponse <String> aResp = get (aClient, WIZARD_PAGE);
    assertEquals (200, aResp.statusCode ());
    assertTrue (aResp.body ().contains (LOGGED_IN_TEXT));
    assertFalse (aResp.body ().contains (WIZARD_FORM_TEXT));

    // Also not by a forged request
    aResp = _postMultipart (aClient, _fields ("wzsviewer", "1.0.0", "check"), "my.sch", m_aSCH);
    assertFalse (aResp.body ().contains ("All checks passed"));
    aResp = _postMultipart (aClient, _fields ("wzsviewer", "1.0.0", "publish"), "my.sch", m_aSCH);
    assertFalse (aResp.body ().contains ("are in the repository"));
    assertFalse (_exists ("com.example:wzsviewer:1.0.0", ".ves"));
    assertFalse (_exists ("com.example:wzsviewer-sch:1.0.0", ".sch"));
  }

  @Test
  public void testUploaderWizardRoundTrip () throws Exception
  {
    final HttpClient aClient = login (UPLOADER_LOGIN, PASSWORD);

    // The form, with the writable repository only, the modes and the engines
    HttpResponse <String> aResp = get (aClient, WIZARD_PAGE);
    assertEquals (200, aResp.statusCode ());
    assertTrue (aResp.body ().contains (WIZARD_FORM_TEXT));
    assertTrue (aResp.body ().contains (WRITABLE_REPOSITORY_ID + " (localfs)"));
    assertFalse (aResp.body ().contains ("example-rules (localfs)"));
    assertTrue (aResp.body ().contains ("Transpile to XSLT before the upload"));
    assertTrue (aResp.body ().contains ("SchXslt2"));
    assertTrue (aResp.body ().contains ("ISO Schematron"));

    // Publish without a check is refused
    aResp = _postMultipart (aClient, _fields ("wzsrules", "1.0.0", "publish"), "my.sch", m_aSCH);
    assertTrue (aResp.body ().contains ("first, look at the preview"), aResp.body ());
    assertFalse (_exists ("com.example:wzsrules:1.0.0", ".ves"));

    // Check: preview, nothing is written
    aResp = _postMultipart (aClient, _fields ("wzsrules", "1.0.0", "check"), "my.sch", m_aSCH);
    assertTrue (aResp.body ().contains ("All checks passed"), aResp.body ());
    assertTrue (aResp.body ().contains ("The generated VES"));
    assertTrue (aResp.body ().contains ("wzsrules-sch"));
    assertTrue (aResp.body ().contains ("schxslt2"), "The default engine");
    assertFalse (_exists ("com.example:wzsrules:1.0.0", ".ves"));
    assertFalse (_exists ("com.example:wzsrules-sch:1.0.0", ".sch"));

    // Publish without selecting the file again: the file is kept in the session
    aResp = _postMultipart (aClient, _fields ("wzsrules", "1.0.0", "publish"), null, null);
    assertTrue (aResp.body ().contains ("The resource and the VES are in the repository"), aResp.body ());
    assertTrue (_exists ("com.example:wzsrules-sch:1.0.0", ".sch"));
    assertTrue (_exists ("com.example:wzsrules:1.0.0", ".ves"));

    // The same input again: nothing to do
    aResp = _postMultipart (aClient, _fields ("wzsrules", "1.0.0", "check"), "my.sch", m_aSCH);
    assertTrue (aResp.body ().contains ("there is nothing to publish"), aResp.body ());

    // A release is never overwritten: a different file for the same version is refused
    aResp = _postMultipart (aClient,
                            _fields ("wzsrules", "1.0.0", "check"),
                            "my.sch",
                            SCH.replace ("An order needs an id", "Other").getBytes (StandardCharsets.UTF_8));
    assertTrue (aResp.body ().contains ("cannot be overwritten"), aResp.body ());
    aResp = _postMultipart (aClient, _fields ("wzsrules", "1.0.0", "publish"), null, null);
    assertTrue (aResp.body ().contains ("first, look at the preview"), aResp.body ());
  }

  @Test
  public void testTranspile () throws Exception
  {
    final HttpClient aClient = login (UPLOADER_LOGIN, PASSWORD);
    final Map <String, String> aFields = _fields ("wzstrans", "1.0.0", "check");
    aFields.put ("mode", "transpile");
    aFields.put ("engine", "iso-schematron");

    HttpResponse <String> aResp = _postMultipart (aClient, aFields, "my.sch", m_aSCH);
    assertTrue (aResp.body ().contains ("All checks passed"), aResp.body ());
    assertTrue (aResp.body ().contains ("The Schematron was converted to an XSLT"), aResp.body ());
    assertTrue (aResp.body ().contains ("wzstrans-xslt"));
    assertFalse (aResp.body ().contains ("wzstrans-sch"));

    aFields.put ("do", "publish");
    aResp = _postMultipart (aClient, aFields, null, null);
    assertTrue (aResp.body ().contains ("The resource and the VES are in the repository"), aResp.body ());
    // Only the XSLT, not the Schematron
    assertTrue (_exists ("com.example:wzstrans-xslt:1.0.0", ".xslt"));
    assertFalse (_exists ("com.example:wzstrans-sch:1.0.0", ".sch"));
    assertTrue (_exists ("com.example:wzstrans:1.0.0", ".ves"));
  }

  @Test
  public void testXsltAsIs () throws Exception
  {
    final HttpClient aClient = login (UPLOADER_LOGIN, PASSWORD);
    final String sXslt = "<?xml version=\"1.0\"?><xsl:stylesheet xmlns:xsl=\"http://www.w3.org/1999/XSL/Transform\" xmlns:svrl=\"http://purl.oclc.org/dsdl/svrl\" version=\"2.0\"><xsl:template match=\"/\"><svrl:schematron-output/></xsl:template></xsl:stylesheet>";
    // The mode follows the file
    HttpResponse <String> aResp = _postMultipart (aClient,
                                                  _fields ("wzsxslt", "1.0.0", "check"),
                                                  "my.xslt",
                                                  sXslt.getBytes (StandardCharsets.UTF_8));
    assertTrue (aResp.body ().contains ("All checks passed"), aResp.body ());
    aResp = _postMultipart (aClient, _fields ("wzsxslt", "1.0.0", "publish"), null, null);
    assertTrue (aResp.body ().contains ("The resource and the VES are in the repository"), aResp.body ());
    assertTrue (_exists ("com.example:wzsxslt-xslt:1.0.0", ".xslt"));

    // An XSLT with xsl:include is refused
    aResp = _postMultipart (aClient,
                            _fields ("wzsxslt2", "1.0.0", "check"),
                            "my.xslt",
                            sXslt.replace ("<xsl:template", "<xsl:include href=\"x.xslt\"/><xsl:template")
                                 .getBytes (StandardCharsets.UTF_8));
    assertTrue (aResp.body ().contains ("The checks found problems"), aResp.body ());
    assertTrue (aResp.body ().contains ("xsl:include"), aResp.body ());
    assertFalse (_exists ("com.example:wzsxslt2:1.0.0", ".ves"));
  }

  @Test
  public void testVersionSuggestionAndPrefill () throws Exception
  {
    final HttpClient aClient = login (UPLOADER_LOGIN, PASSWORD);

    // The version suggestion of an existing VES
    HttpResponse <String> aResp = _postMultipart (aClient, _fields ("order-rules", "9.9.9", "check"), "my.sch", m_aSCH);
    assertTrue (aResp.body ().contains ("Highest release version: 1.0.0"), aResp.body ());
    assertTrue (aResp.body ().contains ("next major: 2.0.0"));

    // Prefill from an existing VES with Schematron
    final Map <String, String> aPrefill = new LinkedHashMap <> ();
    aPrefill.put ("repo", WRITABLE_REPOSITORY_ID);
    aPrefill.put ("prefillves", "com.example:order-rules:1.0.0");
    aPrefill.put ("do", "prefill");
    aResp = _postMultipart (aClient, aPrefill, null, null);
    assertTrue (aResp.body ().contains ("The values were taken from the VES"), aResp.body ());
    assertTrue (aResp.body ().contains ("Example Order - XML Schema and business rules"));
    assertTrue (aResp.body ().contains ("order-sch"));
    assertTrue (aResp.body ().contains ("com.example:order:1.0.0"));

    // A VES with an XSD only cannot be used
    aPrefill.put ("prefillves", "com.example:order:1.0.0");
    aResp = _postMultipart (aClient, aPrefill, null, null);
    assertTrue (aResp.body ().contains ("0 Schematron sections"), aResp.body ());
  }

  @Test
  public void testFormControls () throws Exception
  {
    final HttpClient aClient = login (UPLOADER_LOGIN, PASSWORD);
    HttpResponse <String> aResp = get (aClient, WIZARD_PAGE + "&locale=en_GB");
    assertEquals (200, aResp.statusCode ());
    final String sBody = aResp.body ();
    // Date picker, SPDX select list with "not applicable" as default, searchable base VES
    assertTrue (sBody.contains ("datetimepicker-input"), "date picker");
    assertTrue (sBody.contains ("name=\"released\""));
    assertTrue (sBody.contains ("name=\"spdx\""));
    assertTrue (sBody.contains ("not applicable"));
    assertTrue (sBody.contains ("Apache-2.0 - Apache License 2.0"), "SPDX list");
    assertTrue (sBody.contains ("createTag"), "free values of the base VES");
    assertFalse (sBody.contains ("requires-suggestions"), "no datalist any more");
    aResp = get (aClient, WIZARD_PAGE + "&locale=de_DE");
    assertTrue (aResp.body ().contains ("nicht zutreffend"));
  }

  @Test
  public void testReleaseDateLicenseAndMacOSZip () throws Exception
  {
    final HttpClient aClient = login (UPLOADER_LOGIN, PASSWORD);
    final String sPickerDate = PDTToString.getAsString (LocalDate.of (2026, 12, 24), CApp.DEFAULT_LOCALE);

    // A ZIP as created on macOS: the folder __MACOSX/ contains files named like the real ones
    final byte [] aZip = _zip ("rules/main.sch", SCH, "__MACOSX/rules/._main.sch", "metadata, no Schematron");

    final Map <String, String> aFields = _fields ("wzsmac", "1.0.0", "check");
    aFields.put ("released", sPickerDate);
    aFields.put ("spdx", "Apache-2.0");
    HttpResponse <String> aResp = _postMultipart (aClient, aFields, "mac.zip", aZip);
    String sBody = aResp.body ();
    assertTrue (sBody.contains ("All checks passed"), sBody);
    // The only real Schematron is the main one
    assertTrue (sBody.contains ("rules/main.sch"), sBody);
    assertTrue (sBody.contains ("1 entries of the folder __MACOSX/"), sBody);
    assertTrue (sBody.contains ("&lt;released&gt;2026-12-24&lt;/released&gt;") ||
                sBody.contains ("<released>2026-12-24</released>"),
                "ISO date");
    assertTrue (sBody.contains ("Apache License 2.0"), "license name");
    assertTrue (sBody.contains ("value=\"" + sPickerDate + "\""), "date is kept");

    // An invalid date is reported
    aFields.put ("released", "not a date");
    aResp = _postMultipart (aClient, aFields, "mac.zip", aZip);
    assertFalse (aResp.body ().contains ("All checks passed"));
    assertFalse (_exists ("com.example:wzsmac:1.0.0", ".ves"));

    // Check again with the valid date, then publish
    aFields.put ("released", sPickerDate);
    aResp = _postMultipart (aClient, aFields, "mac.zip", aZip);
    assertTrue (aResp.body ().contains ("All checks passed"), aResp.body ());
    aFields.put ("do", "publish");
    aResp = _postMultipart (aClient, aFields, null, null);
    assertTrue (aResp.body ().contains ("The resource and the VES are in the repository"), aResp.body ());
    assertTrue (_exists ("com.example:wzsmac-sch:1.0.0", ".sch"));
    assertTrue (_exists ("com.example:wzsmac:1.0.0", ".ves"));
  }

  @Test
  public void testZipNeedsTheMainSchematron () throws Exception
  {
    final HttpClient aClient = login (UPLOADER_LOGIN, PASSWORD);
    final byte [] aZip = _zip ("main.sch", SCH, "other.sch", SCH);
    HttpResponse <String> aResp = _postMultipart (aClient, _fields ("wzszip", "1.0.0-SNAPSHOT", "check"), "x.zip", aZip);
    assertTrue (aResp.body ().contains ("select the main Schematron"), aResp.body ());
    assertTrue (aResp.body ().contains ("Schematrons in the ZIP: "));

    final Map <String, String> aFields = _fields ("wzszip", "1.0.0-SNAPSHOT", "check");
    aFields.put ("main", "main.sch");
    aResp = _postMultipart (aClient, aFields, null, null);
    assertTrue (aResp.body ().contains ("All checks passed"), aResp.body ());
    assertTrue (aResp.body ().contains ("resolved in memory"), aResp.body ());
    aFields.put ("do", "publish");
    aResp = _postMultipart (aClient, aFields, null, null);
    assertTrue (aResp.body ().contains ("The resource and the VES are in the repository"), aResp.body ());
    // The resolved Schematron is stored, not the ZIP
    assertTrue (_exists ("com.example:wzszip-sch:1.0.0-SNAPSHOT", ".sch"));
    assertFalse (_exists ("com.example:wzszip-sch:1.0.0-SNAPSHOT", ".zip"));
  }

  @Test
  public void testInvalidInputWritesNothing () throws Exception
  {
    final HttpClient aClient = login (UPLOADER_LOGIN, PASSWORD);
    // No file (the first request of this session)
    HttpResponse <String> aResp = _postMultipart (aClient, _fields ("wzsbad2", "1.0.0", "check"), null, null);
    assertTrue (aResp.body ().contains ("No file was received"));
    // Not a Schematron
    aResp = _postMultipart (aClient,
                            _fields ("wzsbad", "1.0.0", "check"),
                            "my.sch",
                            "not xml".getBytes (StandardCharsets.UTF_8));
    assertTrue (aResp.body ().contains ("The checks found problems"));
    // Publish is refused for what was not checked successfully
    aResp = _postMultipart (aClient, _fields ("wzsbad", "1.0.0", "publish"), null, null);
    assertTrue (aResp.body ().contains ("first, look at the preview"));
    assertFalse (_exists ("com.example:wzsbad:1.0.0", ".ves"));
    assertFalse (_exists ("com.example:wzsbad-sch:1.0.0", ".sch"));
  }

  @Test
  public void testWizardIsAvailableInGerman () throws Exception
  {
    final HttpClient aClient = login (UPLOADER_LOGIN, PASSWORD);

    HttpResponse <String> aResp = get (aClient, WIZARD_PAGE + "&locale=de_DE");
    assertEquals (200, aResp.statusCode ());
    assertTrue (aResp.body ().contains ("Das VES wird nach der Datei erzeugt und hochgeladen"), aResp.body ());
    assertFalse (aResp.body ().contains (WIZARD_FORM_TEXT));
    assertTrue (aResp.body ().contains ("Angemeldet als"));
    assertTrue (aResp.body ().contains ("Modus"));
    assertTrue (aResp.body ().contains ("Nach der Datei: Schematron unverändert"), aResp.body ());
    assertTrue (aResp.body ().contains ("Vor dem Hochladen in XSLT transpilieren"), aResp.body ());
    assertTrue (aResp.body ().contains ("Haupt-Schematron"));
    assertTrue (aResp.body ().contains ("Keine Datei ausgewählt"));
    assertTrue (aResp.body ().contains ("Veröffentlichen"));

    // The language is remembered in the session: the version suggestion of an existing VES
    aResp = _postMultipart (aClient, _fields ("order-rules", "9.9.9", "check"), "my.sch", m_aSCH);
    assertTrue (aResp.body ().contains ("Höchste Release-Version: 1.0.0"), aResp.body ());

    // Publish without a check is refused
    aResp = _postMultipart (aClient, _fields ("wzsde", "1.0.0", "publish"), "my.sch", m_aSCH);
    assertTrue (aResp.body ().contains ("nicht erfolgreich geprüft"), aResp.body ());

    // Check, then publish
    aResp = _postMultipart (aClient, _fields ("wzsde", "1.0.0", "check"), "my.sch", m_aSCH);
    assertTrue (aResp.body ().contains ("Alle Prüfungen waren erfolgreich"), aResp.body ());
    assertTrue (aResp.body ().contains ("Das erzeugte VES:"), aResp.body ());
    assertFalse (aResp.body ().contains ("All checks passed"));
    aResp = _postMultipart (aClient, _fields ("wzsde", "1.0.0", "publish"), null, null);
    assertTrue (aResp.body ().contains ("Abgeschlossen: Die Ressource und das VES sind im Repository"), aResp.body ());
    assertTrue (_exists ("com.example:wzsde:1.0.0", ".ves"));

    // Problems of the check: a ZIP without a Schematron
    aResp = _postMultipart (aClient, _fields ("wzsde2", "1.0.0", "check"), "my.zip", _zip ("readme.txt", "x"));
    assertTrue (aResp.body ().contains ("Die Prüfungen haben Probleme gefunden"), aResp.body ());
    assertTrue (aResp.body ().contains ("enthält kein Schematron"), aResp.body ());

    // The prefill error
    final Map <String, String> aPrefill = new LinkedHashMap <> ();
    aPrefill.put ("repo", WRITABLE_REPOSITORY_ID);
    aPrefill.put ("prefillves", "com.example:order:1.0.0");
    aPrefill.put ("do", "prefill");
    aResp = _postMultipart (aClient, aPrefill, null, null);
    assertTrue (aResp.body ().contains ("0 Schematron-Abschnitte"), aResp.body ());

    // Back to English
    aResp = get (aClient, WIZARD_PAGE + "&locale=en_GB");
    assertTrue (aResp.body ().contains (WIZARD_FORM_TEXT));
    assertFalse (aResp.body ().contains ("Das VES wird nach der Datei erzeugt und hochgeladen"));
  }
}
