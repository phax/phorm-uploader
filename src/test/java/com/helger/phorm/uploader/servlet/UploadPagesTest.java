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
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.helger.diver.api.coord.DVRCoordinate;
import com.helger.diver.repo.RepoStorageKeyOfArtefact;
import com.helger.phorm.uploader.config.CApp;
import com.helger.phorm.uploader.phorm.PhormService;
import com.helger.phorm.uploader.repo.RepositoryRegistry;
import com.helger.phorm.uploader.repo.TestRepositories;
import com.helger.photon.audit.IAuditItem;
import com.helger.photon.security.mgr.PhotonSecurityManager;
import com.helger.photon.security.user.IUser;
import com.helger.photon.security.user.IUserManager;

/**
 * Tests the pages "Upload" and "Validate": access control and a round trip with a real multipart
 * upload into the writable repository of the web tests.
 *
 * @author Philip Helger
 */
public final class UploadPagesTest extends AbstractWebAppTest
{
  private static final String VIEWER_LOGIN = "upviewer@example.org";
  private static final String UPLOADER_LOGIN = "upuploader@example.org";
  private static final String PASSWORD = "Test-Passw0rd-1";

  private static final String UPLOAD_PAGE = "/secure?menuitem=upload";
  private static final String VALIDATE_PAGE = "/secure?menuitem=validate";

  /** Text that is only contained in a page of a logged in user */
  private static final String LOGGED_IN_TEXT = "Logged in as";
  /** Text that is contained in the login screen */
  private static final String LOGIN_SCREEN_TEXT = "validate-login-credentials";
  /** Text of the upload form */
  private static final String UPLOAD_FORM_TEXT = "Check only";
  private static final String VALIDATE_FORM_TEXT = "scuba validate";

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
                                                final String sPath,
                                                final Map <String, String> aFields,
                                                final String sFileField,
                                                final List <String> aFileNames,
                                                final List <byte []> aFileContents) throws Exception
  {
    final String sBoundary = "----phormtest" + System.nanoTime ();
    final ByteArrayOutputStream aBAOS = new ByteArrayOutputStream ();
    for (final Map.Entry <String, String> aEntry : withNonce (aClient, aFields).entrySet ())
      aBAOS.write ((("--" + sBoundary + "\r\nContent-Disposition: form-data; name=\"" + aEntry.getKey () + "\"\r\n\r\n" + aEntry.getValue () + "\r\n")).getBytes (StandardCharsets.UTF_8));
    for (int i = 0; i < aFileNames.size (); i++)
    {
      aBAOS.write (("--" +
                    sBoundary +
                    "\r\nContent-Disposition: form-data; name=\"" +
                    sFileField +
                    "\"; filename=\"" +
                    aFileNames.get (i) +
                    "\"\r\nContent-Type: application/octet-stream\r\n\r\n").getBytes (StandardCharsets.UTF_8));
      aBAOS.write (aFileContents.get (i));
      aBAOS.write ("\r\n".getBytes (StandardCharsets.UTF_8));
    }
    aBAOS.write (("--" + sBoundary + "--\r\n").getBytes (StandardCharsets.UTF_8));
    return aClient.send (HttpRequest.newBuilder (URI.create ("http://localhost:" + getPort () + sPath))
                                    .header ("Content-Type", "multipart/form-data; boundary=" + sBoundary)
                                    .POST (HttpRequest.BodyPublishers.ofByteArray (aBAOS.toByteArray ()))
                                    .build (),
                         HttpResponse.BodyHandlers.ofString ());
  }

  private Map <String, String> _uploadFields (final String sRepo,
                                              final String sVersion,
                                              final String sDo,
                                              final boolean bConfirm)
  {
    final Map <String, String> ret = new LinkedHashMap <> ();
    ret.put ("repo", sRepo);
    ret.put ("group", "com.example");
    ret.put ("artifact", "order-xsd");
    ret.put ("version", sVersion);
    ret.put ("do", sDo);
    if (bConfirm)
      ret.put ("confirm", "true");
    return ret;
  }

  private HttpResponse <String> _upload (final HttpClient aClient,
                                         final String sRepo,
                                         final String sVersion,
                                         final String sDo,
                                         final boolean bConfirm,
                                         final byte [] aContent) throws Exception
  {
    return _postMultipart (aClient,
                           UPLOAD_PAGE,
                           _uploadFields (sRepo, sVersion, sDo, bConfirm),
                           "file",
                           List.of ("my.xsd"),
                           List.of (aContent));
  }

  private static boolean _exists (final String sVersion)
  {
    try
    {
      return RepositoryRegistry.getInstance ()
                               .withReadAccess (WRITABLE_REPOSITORY_ID,
                                                aEntry -> Boolean.valueOf (aEntry.getStorage ()
                                                                                 .getRepoStorage ()
                                                                                 .exists (RepoStorageKeyOfArtefact.of (DVRCoordinate.parseOrNull ("com.example:order-xsd:" +
                                                                                                                                                 sVersion),
                                                                                                                       ".xsd"))))
                               .booleanValue ();
    }
    catch (final Exception ex)
    {
      throw new IllegalStateException (ex);
    }
  }

  @Test
  public void testAnonymousCannotUploadOrValidate () throws Exception
  {
    final HttpClient aClient = createClient ();
    for (final String sPage : new String [] { UPLOAD_PAGE, VALIDATE_PAGE })
    {
      final HttpResponse <String> aResp = get (aClient, sPage);
      assertTrue (aResp.body ().contains (LOGIN_SCREEN_TEXT), sPage);
      assertFalse (aResp.body ().contains (UPLOAD_FORM_TEXT), sPage);
      assertFalse (aResp.body ().contains (VALIDATE_FORM_TEXT), sPage);
    }
    final HttpResponse <String> aPost = _upload (aClient, WRITABLE_REPOSITORY_ID, "50", "upload", false, m_aXSD);
    assertTrue (aPost.body ().contains (LOGIN_SCREEN_TEXT));
    assertFalse (aPost.body ().contains ("The artefact was uploaded"));
    assertFalse (_exists ("50"));
    final HttpResponse <String> aValidate = _postMultipart (aClient,
                                                            VALIDATE_PAGE,
                                                            Map.of ("action", "perform"),
                                                            "file",
                                                            List.of ("my.xsd"),
                                                            List.of (m_aXSD));
    assertTrue (aValidate.body ().contains (LOGIN_SCREEN_TEXT));
    assertFalse (aValidate.body ().contains ("is valid"));
  }

  @Test
  public void testViewerCannotUploadButCanValidate () throws Exception
  {
    final HttpClient aClient = login (VIEWER_LOGIN, PASSWORD);

    // The upload page is not available: ph-oton shows another page
    HttpResponse <String> aResp = get (aClient, UPLOAD_PAGE);
    assertEquals (200, aResp.statusCode ());
    assertTrue (aResp.body ().contains (LOGGED_IN_TEXT));
    assertFalse (aResp.body ().contains (UPLOAD_FORM_TEXT));

    // Also not by POST
    aResp = _upload (aClient, WRITABLE_REPOSITORY_ID, "51", "upload", false, m_aXSD);
    assertFalse (aResp.body ().contains ("The artefact was uploaded"));
    assertFalse (aResp.body ().contains ("Would be uploaded"));
    assertFalse (_exists ("51"));

    // The validate page works
    aResp = get (aClient, VALIDATE_PAGE);
    assertEquals (200, aResp.statusCode ());
    assertTrue (aResp.body ().contains (VALIDATE_FORM_TEXT));
    aResp = _postMultipart (aClient,
                            VALIDATE_PAGE,
                            Map.of ("action", "perform", "repo", ""),
                            "file",
                            List.of ("good.xsd", "bad.xsd", "other.txt"),
                            List.of (m_aXSD, "not xml".getBytes (StandardCharsets.UTF_8), m_aXSD));
    assertEquals (200, aResp.statusCode ());
    assertTrue (aResp.body ().contains ("good.xsd"), aResp.body ());
    assertTrue (aResp.body ().contains ("The file is valid"));
    assertTrue (aResp.body ().contains ("The file is not valid"));
    assertTrue (aResp.body ().contains ("There is no check for the file extension"));
    assertTrue (aResp.body ().contains ("2 of 3 file(s) are not valid."));
    // Nothing was written
    assertFalse (_exists ("50"));
  }

  @Test
  public void testNavbarHasLanguageDropdownAndLogoutButton () throws Exception
  {
    final HttpClient aClient = login (UPLOADER_LOGIN, PASSWORD);
    final HttpResponse <String> aResp = get (aClient, VALIDATE_PAGE + "&locale=en_GB");
    final String sBody = aResp.body ();

    // Language selector uses the ph-oton request parameter, once per link
    assertTrue (sBody.contains ("dropdown-toggle"), sBody);
    assertTrue (sBody.contains ("Deutsch"), sBody);
    assertTrue (sBody.contains ("English"), sBody);
    assertTrue (sBody.contains ("locale=de_DE"), sBody);
    assertFalse (sBody.contains ("locale=en_GB&amp;locale=") || sBody.contains ("locale=en_GB&locale="), sBody);

    // The flags of the languages (Famfam flags)
    assertTrue (sBody.contains ("icon-famfam-flag"), sBody);

    // Logout is a button and comes after the language selector
    final int nLanguage = sBody.indexOf ("dropdown-toggle");
    final int nLogout = sBody.indexOf ("class=\"btn btn-outline-secondary\"", nLanguage);
    assertTrue (nLogout > nLanguage, sBody);
  }

  @Test
  public void testNoWritableRepositoryWarningLinksToRepositoriesPage () throws Exception
  {
    final Path aConfig = Path.of (System.getProperty ("phorm.uploader.repository.config"));
    final String sOriginal = Files.readString (aConfig, StandardCharsets.UTF_8);
    try
    {
      // Only a read-only repository
      final int nStart = sOriginal.indexOf ("<repository ", sOriginal.indexOf ("<repository ") + 1);
      Files.writeString (aConfig,
                         sOriginal.substring (0, nStart) + "</repositories>\n",
                         StandardCharsets.UTF_8);
      RepositoryRegistry.getInstance ().reload ();

      final HttpClient aClient = login (UPLOADER_LOGIN, PASSWORD);
      HttpResponse <String> aResp = get (aClient, "/secure?menuitem=upload&locale=en_GB");
      assertTrue (aResp.body ().contains ("A repository must be configured with writable="), aResp.body ());
      assertTrue (aResp.body ().matches ("(?s).*see the page <a href=\"[^\"]*menuitem=repositories[^\"]*\">Repositories</a>\\..*"),
                  aResp.body ());

      aResp = get (aClient, "/secure?menuitem=upload&locale=de_DE");
      assertTrue (aResp.body ().matches ("(?s).*siehe die Seite <a href=\"[^\"]*menuitem=repositories[^\"]*\">Repositories</a>\\..*"),
                  aResp.body ());
    }
    finally
    {
      Files.writeString (aConfig, sOriginal, StandardCharsets.UTF_8);
      RepositoryRegistry.getInstance ().reload ();
    }
  }

  @Test
  public void testValidatePageIsAvailableInGerman () throws Exception
  {
    final HttpClient aClient = login (UPLOADER_LOGIN, PASSWORD);
    HttpResponse <String> aResp = get (aClient, VALIDATE_PAGE + "&locale=de_DE");
    assertEquals (200, aResp.statusCode ());
    assertTrue (aResp.body ().contains ("Dateien prüfen, ohne sie hochzuladen"), aResp.body ());
    assertFalse (aResp.body ().contains ("Check files without uploading them"));
    assertTrue (aResp.body ().contains ("Angemeldet als"));
    assertTrue (aResp.body ().contains ("locale=en_GB"));

    // The language is remembered for the session
    aResp = get (aClient, VALIDATE_PAGE);
    assertTrue (aResp.body ().contains ("Dateien prüfen, ohne sie hochzuladen"), aResp.body ());

    aResp = get (aClient, VALIDATE_PAGE + "&locale=en_GB");
    assertTrue (aResp.body ().contains ("Check files without uploading them"));
    assertFalse (aResp.body ().contains ("Dateien prüfen, ohne sie hochzuladen"));

    aResp = _postMultipart (aClient,
                            VALIDATE_PAGE + "&locale=de_DE",
                            Map.of ("action", "perform", "repo", ""),
                            "file",
                            List.of ("good.xsd", "bad.xsd"),
                            List.of (m_aXSD, "not xml".getBytes (StandardCharsets.UTF_8)));
    assertEquals (200, aResp.statusCode ());
    assertTrue (aResp.body ().contains ("Die Datei ist gültig"), aResp.body ());
    assertTrue (aResp.body ().contains ("1 von 2 Datei(en) sind nicht gültig."), aResp.body ());
  }

  @Test
  public void testAutoReloadAfterUpload () throws Exception
  {
    final HttpClient aClient = login (UPLOADER_LOGIN, PASSWORD);
    PhormService.getInstance ().setAutoReload (true);
    try
    {
      final int nBefore = FAKE_PHORM.getReloadRequestCount ();
      final HttpResponse <String> aResp = _upload (aClient, WRITABLE_REPOSITORY_ID, "80", "upload", false, m_aXSD);
      assertTrue (aResp.body ().contains ("The artefact was uploaded"));
      assertEquals (nBefore + 1, FAKE_PHORM.getReloadRequestCount ());
      assertTrue (aResp.body ().contains ("Added VESIDs"));
      assertTrue (aResp.body ().contains ("com.example:order:1"));
      assertFalse (aResp.body ().contains ("Reload phorm now"));

      // A refused upload does not reload
      final HttpResponse <String> aRefused = _upload (aClient, WRITABLE_REPOSITORY_ID, "80", "upload", false, m_aXSD);
      assertTrue (aRefused.body ().contains ("cannot be overwritten"));
      assertEquals (nBefore + 1, FAKE_PHORM.getReloadRequestCount ());

      // Neither does a check only
      final HttpResponse <String> aCheck = _upload (aClient, WRITABLE_REPOSITORY_ID, "81", "check", false, m_aXSD);
      assertTrue (aCheck.body ().contains ("Would be uploaded"));
      assertEquals (nBefore + 1, FAKE_PHORM.getReloadRequestCount ());
    }
    finally
    {
      PhormService.getInstance ().setAutoReload (false);
    }
  }

  @Test
  public void testUploaderRoundTrip () throws Exception
  {
    final HttpClient aClient = login (UPLOADER_LOGIN, PASSWORD);

    // Only writable repositories are offered
    HttpResponse <String> aResp = get (aClient, UPLOAD_PAGE);
    assertEquals (200, aResp.statusCode ());
    assertTrue (aResp.body ().contains (UPLOAD_FORM_TEXT));
    assertTrue (aResp.body ().contains (WRITABLE_REPOSITORY_ID + " (localfs)"));
    assertFalse (aResp.body ().contains ("example-rules (localfs)"));

    // Check only
    aResp = _upload (aClient, WRITABLE_REPOSITORY_ID, "60", "check", false, m_aXSD);
    assertTrue (aResp.body ().contains ("Would be uploaded"), aResp.body ());
    assertFalse (_exists ("60"));

    // Upload
    final int nReloads = FAKE_PHORM.getReloadRequestCount ();
    aResp = _upload (aClient, WRITABLE_REPOSITORY_ID, "60", "upload", false, m_aXSD);
    assertTrue (aResp.body ().contains ("The artefact was uploaded"));
    assertTrue (_exists ("60"));
    // The repository is read by phorm and the reload is manual: a button is offered, nothing is reloaded
    assertTrue (aResp.body ().contains ("Reload phorm now"));
    assertEquals (nReloads, FAKE_PHORM.getReloadRequestCount ());

    // A release is never overwritten
    aResp = _upload (aClient, WRITABLE_REPOSITORY_ID, "60", "upload", false, m_aXSD);
    assertTrue (aResp.body ().contains ("cannot be overwritten"));
    aResp = _upload (aClient, WRITABLE_REPOSITORY_ID, "1", "upload", false, m_aXSD);
    assertTrue (aResp.body ().contains ("cannot be overwritten"));

    // Invalid content
    aResp = _upload (aClient, WRITABLE_REPOSITORY_ID, "61", "upload", false, "not xml".getBytes (StandardCharsets.UTF_8));
    assertTrue (aResp.body ().contains ("The file is not valid"));
    assertFalse (_exists ("61"));

    // The read-only repository is refused even if the request is forged
    aResp = _upload (aClient, "example-rules", "62", "upload", false, m_aXSD);
    assertTrue (aResp.body ().contains ("read-only"));

    // A SNAPSHOT needs the confirmation
    aResp = _upload (aClient, WRITABLE_REPOSITORY_ID, "62-SNAPSHOT", "upload", false, m_aXSD);
    assertTrue (aResp.body ().contains ("Tick the confirmation"));
    assertFalse (_exists ("62-SNAPSHOT"));
    aResp = _upload (aClient, WRITABLE_REPOSITORY_ID, "62-SNAPSHOT", "upload", true, m_aXSD);
    assertTrue (aResp.body ().contains ("The artefact was uploaded"));
    assertTrue (_exists ("62-SNAPSHOT"));
    aResp = _upload (aClient, WRITABLE_REPOSITORY_ID, "62-SNAPSHOT", "upload", true, m_aXSD);
    assertTrue (aResp.body ().contains ("The existing SNAPSHOT artefact was overwritten"));

    // Too large (the limit is 10 MB, the request limit is higher)
    aResp = _upload (aClient, WRITABLE_REPOSITORY_ID, "63", "upload", false, new byte [11 * 1024 * 1024]);
    assertTrue (aResp.body ().contains ("Too large"), aResp.body ());
    assertFalse (_exists ("63"));

    // A request that is much too large: nothing is written and the page does not break
    aResp = _upload (aClient, WRITABLE_REPOSITORY_ID, "64", "upload", false, new byte [70 * 1024 * 1024]);
    assertEquals (200, aResp.statusCode ());
    assertFalse (_exists ("64"));

    // No file
    aResp = _postMultipart (aClient, UPLOAD_PAGE, _uploadFields (WRITABLE_REPOSITORY_ID, "65", "upload", false), "file", List.of (), List.of ());
    assertTrue (aResp.body ().contains ("No file was received"));
    assertFalse (_exists ("65"));

    // The audit contains the attempts: success and refusals
    final String sCoord = "com.example:order-xsd:60";
    boolean bFoundOK = false;
    boolean bFoundRefused = false;
    for (int i = 0; i < 50 && !(bFoundOK && bFoundRefused); i++)
    {
      for (final IAuditItem aItem : PhotonSecurityManager.getAuditMgr ().getLastAuditItems (200))
        if (aItem.getAction ().contains (sCoord))
        {
          if (aItem.isSuccess () && aItem.getAction ().contains ("UPLOADED"))
            bFoundOK = true;
          if (!aItem.isSuccess () && aItem.getAction ().contains ("REFUSED_WORM"))
            bFoundRefused = true;
        }
      if (!(bFoundOK && bFoundRefused))
        Thread.sleep (100);
    }
    assertTrue (bFoundOK, "no audit item of the upload");
    assertTrue (bFoundRefused, "no audit item of the refused upload");
  }

  @Test
  public void testUploadNeedsPost () throws Exception
  {
    final HttpClient aClient = login (UPLOADER_LOGIN, PASSWORD);
    // A GET with all parameters writes nothing
    final HttpResponse <String> aResp = get (aClient,
                                             UPLOAD_PAGE +
                                                      "&repo=" +
                                                      WRITABLE_REPOSITORY_ID +
                                                      "&group=com.example&artifact=order-xsd&version=70&do=upload");
    assertEquals (200, aResp.statusCode ());
    assertTrue (aResp.body ().contains (UPLOAD_FORM_TEXT));
    assertFalse (aResp.body ().contains ("The artefact was uploaded"));
    assertFalse (_exists ("70"));
  }
}
