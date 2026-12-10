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
import java.util.Locale;
import java.time.LocalDate;
import java.nio.file.Files;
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
import com.helger.phorm.uploader.repo.TestRepositories;
import com.helger.photon.security.mgr.PhotonSecurityManager;
import com.helger.photon.security.user.IUser;
import com.helger.photon.security.user.IUserManager;

/**
 * Tests the page "Publish XSD": access control and the complete wizard (check, publish) with real
 * multipart uploads into the writable repository of the web tests.
 *
 * @author Philip Helger
 */
public final class XsdWizardPageTest extends AbstractWebAppTest
{
  private static final String VIEWER_LOGIN = "wzviewer@example.org";
  private static final String UPLOADER_LOGIN = "wzuploader@example.org";
  private static final String PASSWORD = "Test-Passw0rd-1";

  private static final String WIZARD_PAGE = "/secure?menuitem=publish_xsd";

  /** Text that is only contained in a page of a logged in user */
  private static final String LOGGED_IN_TEXT = "Logged in as";
  /** Text that is contained in the login screen */
  private static final String LOGIN_SCREEN_TEXT = "validate-login-credentials";
  /** Text of the wizard form */
  private static final String WIZARD_FORM_TEXT = "The VES is generated and uploaded after the file";

  private byte [] m_aXSD;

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
    m_aXSD = Files.readAllBytes (new java.io.File (TestRepositories.getExampleDir (),
                                                   "example-rules/com/example/order-xsd/1/order-xsd-1.xsd").toPath ());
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

  private static byte [] _zip () throws Exception
  {
    final String sNS = "urn:example:wizardpage:1.0";
    final String sHead = "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n<xs:schema xmlns:xs=\"http://www.w3.org/2001/XMLSchema\" xmlns=\"" +
                         sNS +
                         "\" targetNamespace=\"" +
                         sNS +
                         "\" elementFormDefault=\"qualified\">\n";
    final ByteArrayOutputStream aBAOS = new ByteArrayOutputStream ();
    try (final ZipOutputStream aZOS = new ZipOutputStream (aBAOS))
    {
      aZOS.putNextEntry (new ZipEntry ("main.xsd"));
      aZOS.write ((sHead +
                   "<xs:include schemaLocation=\"types.xsd\"/>\n<xs:element name=\"root\" type=\"RootType\"/>\n</xs:schema>\n").getBytes (StandardCharsets.UTF_8));
      aZOS.closeEntry ();
      aZOS.putNextEntry (new ZipEntry ("types.xsd"));
      aZOS.write ((sHead + "<xs:complexType name=\"RootType\"><xs:sequence/></xs:complexType>\n</xs:schema>\n").getBytes (StandardCharsets.UTF_8));
      aZOS.closeEntry ();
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

    aResp = _postMultipart (aClient, _fields ("wzanon", "1.0.0", "check"), "my.xsd", m_aXSD);
    assertTrue (aResp.body ().contains (LOGIN_SCREEN_TEXT));
    aResp = _postMultipart (aClient, _fields ("wzanon", "1.0.0", "publish"), "my.xsd", m_aXSD);
    assertTrue (aResp.body ().contains (LOGIN_SCREEN_TEXT));
    assertFalse (_exists ("com.example:wzanon:1.0.0", ".ves"));
    assertFalse (_exists ("com.example:wzanon-xsd:1.0.0", ".xsd"));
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
    aResp = _postMultipart (aClient, _fields ("wzviewer", "1.0.0", "check"), "my.xsd", m_aXSD);
    assertFalse (aResp.body ().contains ("All checks passed"));
    aResp = _postMultipart (aClient, _fields ("wzviewer", "1.0.0", "publish"), "my.xsd", m_aXSD);
    assertFalse (aResp.body ().contains ("are in the repository"));
    assertFalse (_exists ("com.example:wzviewer:1.0.0", ".ves"));
    assertFalse (_exists ("com.example:wzviewer-xsd:1.0.0", ".xsd"));
  }

  @Test
  public void testUploaderWizardRoundTrip () throws Exception
  {
    final HttpClient aClient = login (UPLOADER_LOGIN, PASSWORD);

    // The form, with the writable repository only
    HttpResponse <String> aResp = get (aClient, WIZARD_PAGE);
    assertEquals (200, aResp.statusCode ());
    assertTrue (aResp.body ().contains (WIZARD_FORM_TEXT));
    assertTrue (aResp.body ().contains (WRITABLE_REPOSITORY_ID + " (localfs)"));
    assertFalse (aResp.body ().contains ("example-rules (localfs)"));

    // Publish without a check is refused
    aResp = _postMultipart (aClient, _fields ("wzinvoice", "1.0.0", "publish"), "my.xsd", m_aXSD);
    assertTrue (aResp.body ().contains ("first, look at the preview"), aResp.body ());
    assertFalse (_exists ("com.example:wzinvoice:1.0.0", ".ves"));

    // Check: preview, nothing is written
    aResp = _postMultipart (aClient, _fields ("wzinvoice", "1.0.0", "check"), "my.xsd", m_aXSD);
    assertTrue (aResp.body ().contains ("All checks passed"), aResp.body ());
    assertTrue (aResp.body ().contains ("The generated VES"));
    assertTrue (aResp.body ().contains ("wzinvoice-xsd"));
    assertTrue (aResp.body ().contains ("1 (last): VES") || aResp.body ().contains ("2 (last): VES"));
    assertFalse (_exists ("com.example:wzinvoice:1.0.0", ".ves"));
    assertFalse (_exists ("com.example:wzinvoice-xsd:1.0.0", ".xsd"));

    // Publish without selecting the file again: the file is kept in the session
    aResp = _postMultipart (aClient, _fields ("wzinvoice", "1.0.0", "publish"), null, null);
    assertTrue (aResp.body ().contains ("The XSD and the VES are in the repository"), aResp.body ());
    assertTrue (_exists ("com.example:wzinvoice-xsd:1.0.0", ".xsd"));
    assertTrue (_exists ("com.example:wzinvoice:1.0.0", ".ves"));

    // The same input again: nothing to do
    aResp = _postMultipart (aClient, _fields ("wzinvoice", "1.0.0", "check"), "my.xsd", m_aXSD);
    assertTrue (aResp.body ().contains ("there is nothing to publish"), aResp.body ());

    // A release is never overwritten: a different file for the same version is refused
    aResp = _postMultipart (aClient,
                            _fields ("wzinvoice", "1.0.0", "check"),
                            "my.xsd",
                            new String (m_aXSD, StandardCharsets.UTF_8).replace ("</xs:schema>",
                                                                                 "<!-- other --></xs:schema>")
                                                                       .getBytes (StandardCharsets.UTF_8));
    assertTrue (aResp.body ().contains ("cannot be overwritten"), aResp.body ());
    aResp = _postMultipart (aClient, _fields ("wzinvoice", "1.0.0", "publish"), null, null);
    assertTrue (aResp.body ().contains ("first, look at the preview"), aResp.body ());
  }

  @Test
  public void testFormControls () throws Exception
  {
    final HttpClient aClient = login (UPLOADER_LOGIN, PASSWORD);

    // English: date picker, SPDX select list with "not applicable" as default, searchable base VES
    HttpResponse <String> aResp = get (aClient, WIZARD_PAGE + "&locale=en_GB");
    assertEquals (200, aResp.statusCode ());
    String sBody = aResp.body ();
    assertTrue (sBody.contains ("datetimepicker-input"), "date picker");
    assertTrue (sBody.contains ("name=\"released\""));
    assertTrue (sBody.contains ("<select"));
    assertTrue (sBody.contains ("name=\"spdx\""));
    assertTrue (sBody.contains ("<option value=\"\">not applicable</option>") ||
                sBody.contains ("<option selected=\"selected\" value=\"\">not applicable</option>"),
                "SPDX default");
    assertTrue (sBody.contains ("Apache-2.0 - Apache License 2.0"), "SPDX list");
    assertTrue (sBody.contains ("name=\"requires\""));
    assertTrue (sBody.contains ("createTag"), "free values of the base VES");
    assertTrue (sBody.contains ("select2"));
    assertFalse (sBody.contains ("requires-suggestions"), "no datalist any more");

    // German
    aResp = get (aClient, WIZARD_PAGE + "&locale=de_DE");
    sBody = aResp.body ();
    assertTrue (sBody.contains ("nicht zutreffend"));
    assertTrue (sBody.contains ("kein Basis-VES"));
  }

  @Test
  public void testReleaseDateAndLicenseAndMacOSZip () throws Exception
  {
    final HttpClient aClient = login (UPLOADER_LOGIN, PASSWORD);
    // The date picker posts the date in the format of the display locale
    final Locale aLocale = CApp.DEFAULT_LOCALE;
    final String sPickerDate = PDTToString.getAsString (LocalDate.of (2026, 12, 24), aLocale);

    // A ZIP as created on macOS: the folder __MACOSX/ contains files named like the real ones
    final ByteArrayOutputStream aBAOS = new ByteArrayOutputStream ();
    try (final ZipOutputStream aZOS = new ZipOutputStream (aBAOS))
    {
      aZOS.putNextEntry (new ZipEntry ("schema/mac.xsd"));
      aZOS.write (m_aXSD);
      aZOS.closeEntry ();
      aZOS.putNextEntry (new ZipEntry ("__MACOSX/schema/._mac.xsd"));
      aZOS.write (new byte [] { 0, 5, 22, 7, 0, 2, 0, 0 });
      aZOS.closeEntry ();
    }

    final Map <String, String> aFields = _fields ("wzmac", "1.0.0", "check");
    aFields.put ("released", sPickerDate);
    aFields.put ("spdx", "Apache-2.0");
    HttpResponse <String> aResp = _postMultipart (aClient, aFields, "mac.zip", aBAOS.toByteArray ());
    String sBody = aResp.body ();
    assertTrue (sBody.contains ("All checks passed"), sBody);
    // Stored in the ISO format, with the name of the license
    assertTrue (sBody.contains ("&lt;released&gt;2026-12-24&lt;/released&gt;") ||
                sBody.contains ("<released>2026-12-24</released>"),
                "ISO date");
    assertTrue (sBody.contains ("Apache License 2.0"), "license name");
    // The only real XSD is the main one
    assertTrue (sBody.contains ("schema/mac.xsd"), sBody);
    assertTrue (sBody.contains ("1 entries of the folder __MACOSX/"), sBody);
    assertFalse (sBody.contains ("<main>__MACOSX"));
    // The date comes back in the format of the picker
    assertTrue (sBody.contains ("value=\"" + sPickerDate + "\""), "date is kept");

    // An invalid date is reported and nothing is written
    aFields.put ("released", "not a date");
    aResp = _postMultipart (aClient, aFields, "mac.zip", aBAOS.toByteArray ());
    assertFalse (aResp.body ().contains ("All checks passed"));
    assertFalse (_exists ("com.example:wzmac:1.0.0", ".ves"));

    // Check again with the valid date, then publish: the ZIP is stored as it was uploaded
    aFields.put ("released", sPickerDate);
    aResp = _postMultipart (aClient, aFields, "mac.zip", aBAOS.toByteArray ());
    assertTrue (aResp.body ().contains ("All checks passed"), aResp.body ());
    aFields.put ("do", "publish");
    aResp = _postMultipart (aClient, aFields, null, null);
    assertTrue (aResp.body ().contains ("The XSD and the VES are in the repository"), aResp.body ());
    assertTrue (_exists ("com.example:wzmac-xsd:1.0.0", ".zip"));
    assertTrue (_exists ("com.example:wzmac:1.0.0", ".ves"));
  }

  @Test
  public void testVersionSuggestionAndPrefill () throws Exception
  {
    final HttpClient aClient = login (UPLOADER_LOGIN, PASSWORD);

    // The version suggestion of an existing VES
    HttpResponse <String> aResp = _postMultipart (aClient, _fields ("order", "9.9.9", "check"), "my.xsd", m_aXSD);
    assertTrue (aResp.body ().contains ("Highest release version: 1.0.0"), aResp.body ());
    assertTrue (aResp.body ().contains ("next major: 2.0.0"));

    // Prefill from an existing VES
    final Map <String, String> aPrefill = new LinkedHashMap <> ();
    aPrefill.put ("repo", WRITABLE_REPOSITORY_ID);
    aPrefill.put ("prefillves", "com.example:order:1.0.0");
    aPrefill.put ("do", "prefill");
    aResp = _postMultipart (aClient, aPrefill, null, null);
    assertTrue (aResp.body ().contains ("The values were taken from the VES"), aResp.body ());
    assertTrue (aResp.body ().contains ("Example Order - XML Schema only"));
    assertTrue (aResp.body ().contains ("order-xsd"));

    // A VES with Schematron cannot be used
    aPrefill.put ("prefillves", "com.example:order-rules:1.0.0");
    aResp = _postMultipart (aClient, aPrefill, null, null);
    assertTrue (aResp.body ().contains ("no XSD"), aResp.body ());
  }

  @Test
  public void testSnapshotAndZip () throws Exception
  {
    final HttpClient aClient = login (UPLOADER_LOGIN, PASSWORD);

    // ZIP with an include: the main XML Schema is selected from the ZIP content
    final byte [] aZip = _zip ();
    HttpResponse <String> aResp = _postMultipart (aClient, _fields ("wzzip", "1.0.0-SNAPSHOT", "check"), "x.zip", aZip);
    assertTrue (aResp.body ().contains ("select the main XML Schema"), aResp.body ());
    assertTrue (aResp.body ().contains ("XML Schemas in the ZIP: "));
    final Map <String, String> aFields = _fields ("wzzip", "1.0.0-SNAPSHOT", "check");
    aFields.put ("main", "main.xsd");
    aResp = _postMultipart (aClient, aFields, null, null);
    assertTrue (aResp.body ().contains ("All checks passed"), aResp.body ());
    aFields.put ("do", "publish");
    aResp = _postMultipart (aClient, aFields, null, null);
    assertTrue (aResp.body ().contains ("The XSD and the VES are in the repository"), aResp.body ());
    assertTrue (_exists ("com.example:wzzip-xsd:1.0.0-SNAPSHOT", ".zip"));
    assertTrue (_exists ("com.example:wzzip:1.0.0-SNAPSHOT", ".ves"));

    // SNAPSHOT: a different content replaces it, but only after the confirmation
    final byte [] aOther = new String (aZip, StandardCharsets.ISO_8859_1).getBytes (StandardCharsets.ISO_8859_1);
    // (another ZIP with changed content)
    final ByteArrayOutputStream aBAOS = new ByteArrayOutputStream ();
    try (final ZipOutputStream aZOS = new ZipOutputStream (aBAOS))
    {
      aZOS.putNextEntry (new ZipEntry ("main.xsd"));
      aZOS.write (("<?xml version=\"1.0\"?><xs:schema xmlns:xs=\"http://www.w3.org/2001/XMLSchema\"><xs:element name=\"other\" type=\"xs:string\"/></xs:schema>").getBytes (StandardCharsets.UTF_8));
      aZOS.closeEntry ();
    }
    assertNotNull (aOther);
    aFields.put ("do", "check");
    aResp = _postMultipart (aClient, aFields, "x.zip", aBAOS.toByteArray ());
    assertTrue (aResp.body ().contains ("An existing SNAPSHOT artefact would be replaced"), aResp.body ());
    aFields.put ("do", "publish");
    aResp = _postMultipart (aClient, aFields, null, null);
    assertTrue (aResp.body ().contains ("confirm that"), aResp.body ());
    aFields.put ("do", "check");
    aResp = _postMultipart (aClient, aFields, null, null);
    assertTrue (aResp.body ().contains ("An existing SNAPSHOT artefact would be replaced"), aResp.body ());
    aFields.put ("do", "publish");
    aFields.put ("confirm", "true");
    aResp = _postMultipart (aClient, aFields, null, null);
    assertTrue (aResp.body ().contains ("The XSD and the VES are in the repository"), aResp.body ());
  }

  @Test
  public void testInvalidInputWritesNothing () throws Exception
  {
    final HttpClient aClient = login (UPLOADER_LOGIN, PASSWORD);
    // No file (the first request of this session)
    HttpResponse <String> aResp = _postMultipart (aClient, _fields ("wzbad2", "1.0.0", "check"), null, null);
    assertTrue (aResp.body ().contains ("No file was received"));
    // Not an XSD
    aResp = _postMultipart (aClient,
                            _fields ("wzbad", "1.0.0", "check"),
                            "my.xsd",
                            "not xml".getBytes (StandardCharsets.UTF_8));
    assertTrue (aResp.body ().contains ("The checks found problems"));
    // Publish is refused for what was not checked successfully
    aResp = _postMultipart (aClient, _fields ("wzbad", "1.0.0", "publish"), null, null);
    assertTrue (aResp.body ().contains ("first, look at the preview"));
    assertFalse (_exists ("com.example:wzbad:1.0.0", ".ves"));
    assertFalse (_exists ("com.example:wzbad-xsd:1.0.0", ".xsd"));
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
    assertTrue (aResp.body ().contains ("Gruppen-ID"));
    assertTrue (aResp.body ().contains ("Artefakt-ID des VES"));
    assertTrue (aResp.body ().contains ("Keine Datei ausgewählt"));
    assertTrue (aResp.body ().contains ("Vorbefüllen"));
    assertTrue (aResp.body ().contains ("Veröffentlichen"));

    // The language is remembered in the session: the version suggestion of an existing VES
    aResp = _postMultipart (aClient, _fields ("order", "9.9.9", "check"), "my.xsd", m_aXSD);
    assertTrue (aResp.body ().contains ("Höchste Release-Version: 1.0.0"), aResp.body ());
    assertTrue (aResp.body ().contains ("nächste Major-Version: 2.0.0"), aResp.body ());

    // Publish without a check is refused
    aResp = _postMultipart (aClient, _fields ("wzde", "1.0.0", "publish"), "my.xsd", m_aXSD);
    assertTrue (aResp.body ().contains ("nicht erfolgreich geprüft"), aResp.body ());
    assertFalse (aResp.body ().contains ("first, look at the preview"));

    // Check, then publish
    aResp = _postMultipart (aClient, _fields ("wzde", "1.0.0", "check"), "my.xsd", m_aXSD);
    assertTrue (aResp.body ().contains ("Alle Prüfungen waren erfolgreich"), aResp.body ());
    assertTrue (aResp.body ().contains ("Das erzeugte VES:"), aResp.body ());
    assertTrue (aResp.body ().contains ("(zuletzt): VES"), aResp.body ());
    assertTrue (aResp.body ().contains ("Neu"), aResp.body ());
    assertFalse (aResp.body ().contains ("All checks passed"));
    aResp = _postMultipart (aClient, _fields ("wzde", "1.0.0", "publish"), null, null);
    assertTrue (aResp.body ().contains ("Abgeschlossen: Das XSD und das VES sind im Repository"), aResp.body ());
    assertTrue (aResp.body ().contains ("Geschrieben"), aResp.body ());
    assertTrue (_exists ("com.example:wzde:1.0.0", ".ves"));

    // The same input again: nothing to do
    aResp = _postMultipart (aClient, _fields ("wzde", "1.0.0", "check"), "my.xsd", m_aXSD);
    assertTrue (aResp.body ().contains ("es gibt nichts zu veröffentlichen"), aResp.body ());
    assertTrue (aResp.body ().contains ("Bereits mit identischem Inhalt vorhanden"), aResp.body ());

    // Problems of the check
    aResp = _postMultipart (aClient, _fields ("wzde2", "1.0.0", "check"), "my.xsd", "not xml".getBytes (StandardCharsets.UTF_8));
    assertTrue (aResp.body ().contains ("Die Prüfungen haben Probleme gefunden"), aResp.body ());
    assertTrue (aResp.body ().contains ("Die Datei ist nicht gültig:"), aResp.body ());

    // The prefill error
    final Map <String, String> aPrefill = new LinkedHashMap <> ();
    aPrefill.put ("repo", WRITABLE_REPOSITORY_ID);
    aPrefill.put ("prefillves", "com.example:order-rules:1.0.0");
    aPrefill.put ("do", "prefill");
    aResp = _postMultipart (aClient, aPrefill, null, null);
    assertTrue (aResp.body ().contains ("enthält kein XSD"), aResp.body ());

    // Back to English
    aResp = get (aClient, WIZARD_PAGE + "&locale=en_GB");
    assertTrue (aResp.body ().contains (WIZARD_FORM_TEXT));
    assertFalse (aResp.body ().contains ("Das VES wird nach der Datei erzeugt und hochgeladen"));
  }
}
