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
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.helger.datetime.helper.PDTFactory;
import com.helger.diver.api.coord.DVRCoordinate;
import com.helger.diver.repo.RepoStorageKeyOfArtefact;
import com.helger.phive.ves.model.v1.VESStatus1Marshaller;
import com.helger.phive.ves.v10.VesStatusHistoryItemType;
import com.helger.phive.ves.v10.VesStatusHistoryType;
import com.helger.phive.ves.v10.VesStatusType;
import com.helger.phorm.uploader.config.CApp;
import com.helger.phorm.uploader.repo.RepositoryRegistry;
import com.helger.photon.security.mgr.PhotonSecurityManager;
import com.helger.photon.security.user.IUser;
import com.helger.photon.security.user.IUserManager;

/**
 * Tests the page "VES status": access control and a round trip (deprecate, revert, validity,
 * add-status) in the writable repository of the web tests.
 *
 * @author Philip Helger
 */
public final class VesStatusPageTest extends AbstractWebAppTest
{
  private static final String VIEWER_LOGIN = "vsviewer@example.org";
  private static final String UPLOADER_LOGIN = "vsuploader@example.org";
  private static final String PASSWORD = "Test-Passw0rd-1";

  private static final String PAGE = "/secure?menuitem=ves_status";
  private static final String READ_ONLY_REPOSITORY_ID = "example-rules";

  /** Text that is only contained in a page of a logged in user */
  private static final String LOGGED_IN_TEXT = "Logged in as";
  /** Text that is contained in the login screen */
  private static final String LOGIN_SCREEN_TEXT = "validate-login-credentials";
  /** Text of the status of a VES */
  private static final String STATUS_TEXT = "Status of";
  /** Text of the buttons that change a status (the value of the submit button) */
  private static final String DEPRECATE_BUTTON = "value=\"deprecate\"";
  private static final String UNDEPRECATE_BUTTON = "value=\"undeprecate\"";
  private static final String VALIDITY_BUTTON = "value=\"validity\"";
  private static final String ADD_STATUS_BUTTON = "value=\"add-status\"";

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
  }

  private static String _selection (final String sRepo, final String sArtifact, final String sVersion)
  {
    return "&repo=" + sRepo + "&group=com.example&artifact=" + sArtifact + "&version=" + sVersion;
  }

  private HttpResponse <String> _postForm (final HttpClient aClient,
                                           final String sRepo,
                                           final String sArtifact,
                                           final String sVersion,
                                           final Map <String, String> aFields) throws Exception
  {
    final Map <String, String> aAll = new LinkedHashMap <> ();
    aAll.put ("repo", sRepo);
    aAll.put ("group", "com.example");
    aAll.put ("artifact", sArtifact);
    aAll.put ("version", sVersion);
    aAll.putAll (aFields);
    final StringBuilder aBody = new StringBuilder ();
    for (final Map.Entry <String, String> aEntry : aAll.entrySet ())
    {
      if (aBody.length () > 0)
        aBody.append ('&');
      aBody.append (URLEncoder.encode (aEntry.getKey (), StandardCharsets.UTF_8))
           .append ('=')
           .append (URLEncoder.encode (aEntry.getValue (), StandardCharsets.UTF_8));
    }
    return post (aClient, PAGE, aBody.toString ());
  }

  private HttpResponse <String> _postStatusFile (final HttpClient aClient,
                                                 final String sRepo,
                                                 final byte [] aContent,
                                                 final boolean bConfirm) throws Exception
  {
    final String sBoundary = "----phormtest" + System.nanoTime ();
    final ByteArrayOutputStream aBAOS = new ByteArrayOutputStream ();
    final Map <String, String> aFields = new LinkedHashMap <> ();
    aFields.put ("repo", sRepo);
    aFields.put ("do", "add-status");
    if (bConfirm)
      aFields.put ("confirm", "true");
    for (final Map.Entry <String, String> aEntry : withNonce (aClient, aFields).entrySet ())
      aBAOS.write (("--" +
                    sBoundary +
                    "\r\nContent-Disposition: form-data; name=\"" +
                    aEntry.getKey () +
                    "\"\r\n\r\n" +
                    aEntry.getValue () +
                    "\r\n").getBytes (StandardCharsets.UTF_8));
    aBAOS.write (("--" +
                  sBoundary +
                  "\r\nContent-Disposition: form-data; name=\"file\"; filename=\"order-rules.status\"\r\nContent-Type: application/octet-stream\r\n\r\n").getBytes (StandardCharsets.UTF_8));
    aBAOS.write (aContent);
    aBAOS.write ("\r\n".getBytes (StandardCharsets.UTF_8));
    aBAOS.write (("--" + sBoundary + "--\r\n").getBytes (StandardCharsets.UTF_8));
    return aClient.send (HttpRequest.newBuilder (URI.create ("http://localhost:" + getPort () + PAGE))
                                    .header ("Content-Type", "multipart/form-data; boundary=" + sBoundary)
                                    .POST (HttpRequest.BodyPublishers.ofByteArray (aBAOS.toByteArray ()))
                                    .build (),
                         HttpResponse.BodyHandlers.ofString ());
  }

  private static boolean _hasStatus (final String sArtifact, final String sVersion)
  {
    try
    {
      return RepositoryRegistry.getInstance ()
                               .withReadAccess (WRITABLE_REPOSITORY_ID,
                                                aEntry -> Boolean.valueOf (aEntry.getStorage ()
                                                                                 .getRepoStorage ()
                                                                                 .exists (RepoStorageKeyOfArtefact.of (DVRCoordinate.parseOrNull ("com.example:" +
                                                                                                                                                 sArtifact +
                                                                                                                                                 ":" +
                                                                                                                                                 sVersion),
                                                                                                                       ".status"))))
                               .booleanValue ();
    }
    catch (final Exception ex)
    {
      throw new IllegalStateException (ex);
    }
  }

  private static byte [] _createStatusFile (final String sArtifact, final String sVersion)
  {
    final VesStatusType aStatus = new VesStatusType ();
    aStatus.setGroupId ("com.example");
    aStatus.setArtifactId (sArtifact);
    aStatus.setVersion (sVersion);
    aStatus.setStatusLastModified (PDTFactory.getCurrentXMLOffsetDateTimeUTC ());
    final VesStatusHistoryType aHistory = new VesStatusHistoryType ();
    final VesStatusHistoryItemType aItem = new VesStatusHistoryItemType ();
    aItem.setChangeDateTime (PDTFactory.getCurrentXMLOffsetDateTimeUTC ());
    aItem.setAuthor ("uploaded-file");
    aItem.setValue ("Initial status");
    aHistory.addHistoryItem (aItem);
    aStatus.setHistory (aHistory);
    final byte [] ret = new VESStatus1Marshaller ().getAsBytes (aStatus);
    assertNotNull (ret);
    return ret;
  }

  @Test
  public void testAnonymousCannotUseThePage () throws Exception
  {
    final HttpClient aClient = createClient ();
    HttpResponse <String> aResp = get (aClient, PAGE + _selection (WRITABLE_REPOSITORY_ID, "order", "1"));
    assertTrue (aResp.body ().contains (LOGIN_SCREEN_TEXT));
    assertFalse (aResp.body ().contains (STATUS_TEXT));

    aResp = _postForm (aClient, WRITABLE_REPOSITORY_ID, "order", "1", Map.of ("do", "deprecate", "confirm", "true"));
    assertTrue (aResp.body ().contains (LOGIN_SCREEN_TEXT));
    assertFalse (aResp.body ().contains ("marked as deprecated"));
    aResp = _postStatusFile (aClient, WRITABLE_REPOSITORY_ID, _createStatusFile ("order", "1"), true);
    assertTrue (aResp.body ().contains (LOGIN_SCREEN_TEXT));
    assertFalse (_hasStatus ("order", "1"));
  }

  @Test
  public void testViewerCanReadButNotChange () throws Exception
  {
    final HttpClient aClient = login (VIEWER_LOGIN, PASSWORD);

    // Every user that can log in may read
    HttpResponse <String> aResp = get (aClient, PAGE);
    assertEquals (200, aResp.statusCode ());
    assertTrue (aResp.body ().contains (LOGGED_IN_TEXT));
    assertTrue (aResp.body ().contains ("Select a VES of a repository"));

    aResp = get (aClient, PAGE + _selection (WRITABLE_REPOSITORY_ID, "order", "1"));
    assertEquals (200, aResp.statusCode ());
    assertTrue (aResp.body ().contains (STATUS_TEXT));
    assertTrue (aResp.body ().contains ("com.example:order:1"));
    // The resolution of the pseudo versions is shown
    assertTrue (aResp.body ().contains ("latest-active"));
    assertTrue (aResp.body ().contains ("com.example:order:1"));
    // But no way to change something
    assertTrue (aResp.body ().contains ("You need the role &#39;uploader&#39;"));
    assertFalse (aResp.body ().contains (DEPRECATE_BUTTON));
    assertFalse (aResp.body ().contains (VALIDITY_BUTTON));
    assertFalse (aResp.body ().contains (ADD_STATUS_BUTTON));

    // A forged request is refused as well
    aResp = _postForm (aClient, WRITABLE_REPOSITORY_ID, "order", "1", Map.of ("do", "deprecate", "confirm", "true"));
    assertEquals (200, aResp.statusCode ());
    assertTrue (aResp.body ().contains ("You need the role &#39;uploader&#39; to change the status"));
    assertFalse (aResp.body ().contains ("marked as deprecated"));
    aResp = _postStatusFile (aClient, WRITABLE_REPOSITORY_ID, _createStatusFile ("order-rules", "1"), true);
    assertTrue (aResp.body ().contains ("You need the role &#39;uploader&#39; to change the status"));
    assertFalse (_hasStatus ("order", "1"));
    assertFalse (_hasStatus ("order-rules", "1"));
  }

  @Test
  public void testUploaderCannotChangeAReadOnlyRepository () throws Exception
  {
    final HttpClient aClient = login (UPLOADER_LOGIN, PASSWORD);
    HttpResponse <String> aResp = get (aClient, PAGE + _selection (READ_ONLY_REPOSITORY_ID, "order", "1"));
    assertEquals (200, aResp.statusCode ());
    assertTrue (aResp.body ().contains (STATUS_TEXT));
    assertTrue (aResp.body ().contains ("is read-only"));
    assertFalse (aResp.body ().contains (DEPRECATE_BUTTON));

    aResp = _postForm (aClient, READ_ONLY_REPOSITORY_ID, "order", "1", Map.of ("do", "deprecate", "confirm", "true"));
    assertEquals (200, aResp.statusCode ());
    assertTrue (aResp.body ().contains ("is read-only"));
    assertFalse (aResp.body ().contains ("marked as deprecated"));
  }

  @Test
  public void testPageIsAvailableInGerman () throws Exception
  {
    final HttpClient aClient = login (UPLOADER_LOGIN, PASSWORD);
    try
    {
      HttpResponse <String> aResp = get (aClient, PAGE + _selection (WRITABLE_REPOSITORY_ID, "order", "1") + "&locale=de_DE");
      assertEquals (200, aResp.statusCode ());
      final String sBody = aResp.body ();
      assertTrue (sBody.contains ("Status von"), sBody);
      assertTrue (sBody.contains ("Wählen Sie ein VES aus einem Repository aus"), sBody);
      assertTrue (sBody.contains ("Gruppen-ID"), sBody);
      assertTrue (sBody.contains ("Gültig ab"), sBody);
      assertTrue (sBody.contains ("Auflösung von"), sBody);
      assertTrue (sBody.contains ("Als veraltet markieren"), sBody);
      assertTrue (sBody.contains ("Status hochladen"), sBody);
      assertFalse (sBody.contains ("Status of"), sBody);
      assertFalse (sBody.contains ("Select a VES of a repository"), sBody);
      assertFalse (sBody.contains ("Valid from"), sBody);

      // Without the confirmation nothing happens
      aResp = _postForm (aClient, WRITABLE_REPOSITORY_ID, "order", "1", Map.of ("do", "deprecate", "reason", "r"));
      assertTrue (aResp.body ().contains ("Bitte kreuzen Sie die Bestätigung an"), aResp.body ());

      // A refused operation: the result is shown in German, nothing is written
      aResp = _postForm (aClient, WRITABLE_REPOSITORY_ID, "order", "1", Map.of ("do", "validity", "confirm", "true"));
      assertTrue (aResp.body ().contains ("Gültigkeitsdaten festlegen - Abgelehnt"), aResp.body ());
      assertTrue (aResp.body ().contains ("Mindestens einer der Werte Beginn und Ende der Gültigkeit ist erforderlich"),
                  aResp.body ());
      assertFalse (aResp.body ().contains ("At least one of the start"));

      // A wrong date
      aResp = _postForm (aClient,
                         WRITABLE_REPOSITORY_ID,
                         "order",
                         "1",
                         Map.of ("do", "validity", "confirm", "true", "from", "nonsense"));
      assertTrue (aResp.body ().contains ("ist kein gültiges Datum mit Uhrzeit und Offset"), aResp.body ());
      assertTrue (aResp.body ().contains ("Der Beginn der Gültigkeit"), aResp.body ());
    }
    finally
    {
      // The language is remembered in the session
      final HttpResponse <String> aResp = get (aClient, PAGE + _selection (WRITABLE_REPOSITORY_ID, "order", "1") + "&locale=en_GB");
      assertTrue (aResp.body ().contains (STATUS_TEXT));
      assertFalse (aResp.body ().contains ("Status von"));
    }
  }

  @Test
  public void testUploaderRoundTrip () throws Exception
  {
    final HttpClient aClient = login (UPLOADER_LOGIN, PASSWORD);

    // The forms are shown
    HttpResponse <String> aResp = get (aClient, PAGE + _selection (WRITABLE_REPOSITORY_ID, "order", "1"));
    assertEquals (200, aResp.statusCode ());
    assertTrue (aResp.body ().contains (STATUS_TEXT));
    assertTrue (aResp.body ().contains (DEPRECATE_BUTTON));
    assertFalse (aResp.body ().contains (UNDEPRECATE_BUTTON));
    assertTrue (aResp.body ().contains (VALIDITY_BUTTON));
    assertTrue (aResp.body ().contains (ADD_STATUS_BUTTON));
    assertFalse (_hasStatus ("order", "1"));

    // Without the confirmation nothing happens
    aResp = _postForm (aClient, WRITABLE_REPOSITORY_ID, "order", "1", Map.of ("do", "deprecate", "reason", "r"));
    assertTrue (aResp.body ().contains ("please tick the confirmation"));
    assertFalse (_hasStatus ("order", "1"));

    // Deprecate
    aResp = _postForm (aClient,
                       WRITABLE_REPOSITORY_ID,
                       "order",
                       "1",
                       Map.of ("do", "deprecate", "confirm", "true", "reason", "No longer needed"));
    assertEquals (200, aResp.statusCode ());
    assertTrue (aResp.body ().contains ("The VES was marked as deprecated"));
    // The repository is read by phorm: the reload is offered
    assertTrue (aResp.body ().contains ("Reload phorm now"));
    assertTrue (_hasStatus ("order", "1"));
    // The page shows the new state and offers the revert
    assertTrue (aResp.body ().contains ("No longer needed"));
    assertTrue (aResp.body ().contains (UNDEPRECATE_BUTTON));
    assertFalse (aResp.body ().contains (DEPRECATE_BUTTON));
    // The history shows the logged in user
    assertTrue (aResp.body ().contains (UPLOADER_LOGIN));
    // The confirmation is never pre-selected, also not after a confirmed operation
    assertTrue (aResp.body ().contains ("name=\"confirm\""));
    assertFalse (aResp.body ().contains ("type=\"checkbox\" checked=\"checked\""));

    // A replacement that does not exist is refused
    aResp = _postForm (aClient,
                       WRITABLE_REPOSITORY_ID,
                       "order",
                       "1",
                       Map.of ("do", "undeprecate", "confirm", "true"));
    assertTrue (aResp.body ().contains ("The deprecation of the VES was reverted"));
    assertTrue (aResp.body ().contains (DEPRECATE_BUTTON));
    aResp = _postForm (aClient,
                       WRITABLE_REPOSITORY_ID,
                       "order",
                       "1",
                       Map.of ("do", "deprecate", "confirm", "true", "replacement", "com.example:nope:1"));
    assertTrue (aResp.body ().contains ("does not exist"));
    assertFalse (aResp.body ().contains ("The VES was marked as deprecated"));

    // Validity: invalid input is reported, nothing is written
    aResp = _postForm (aClient,
                       WRITABLE_REPOSITORY_ID,
                       "order",
                       "1",
                       Map.of ("do", "validity", "confirm", "true", "from", "yesterday"));
    assertTrue (aResp.body ().contains ("is not a valid date and time"));
    aResp = _postForm (aClient,
                       WRITABLE_REPOSITORY_ID,
                       "order",
                       "1",
                       Map.of ("do", "validity",
                               "confirm", "true",
                               "from", "2026-01-01T00:00:00Z",
                               "to", "2026-12-31T23:59:59Z"));
    assertTrue (aResp.body ().contains ("The validity dates of the VES were updated"));
    assertTrue (aResp.body ().contains ("2026-12-31T23:59:59Z"));

    // The pseudo versions are resolved at a point in time
    aResp = get (aClient, PAGE + _selection (WRITABLE_REPOSITORY_ID, "order", "1") + "&at=2030-01-01T00:00:00Z");
    assertEquals (200, aResp.statusCode ());
    assertTrue (aResp.body ().contains ("none"));
    aResp = get (aClient, PAGE + _selection (WRITABLE_REPOSITORY_ID, "order", "1") + "&at=2026-06-01T00:00:00Z");
    assertTrue (aResp.body ().contains ("latest-active at 2026-06-01T00:00:00Z"));

    // Add a status file for a VES without status
    assertFalse (_hasStatus ("order-rules", "1"));
    aResp = _postStatusFile (aClient, WRITABLE_REPOSITORY_ID, _createStatusFile ("order-rules", "1"), false);
    assertTrue (aResp.body ().contains ("please tick the confirmation"));
    assertFalse (_hasStatus ("order-rules", "1"));
    final byte [] aStatusFile = _createStatusFile ("order-rules", "1");
    aResp = _postStatusFile (aClient, WRITABLE_REPOSITORY_ID, aStatusFile, true);
    assertEquals (200, aResp.statusCode ());
    assertTrue (aResp.body ().contains ("The status of &#39;com.example:order-rules:1&#39; was uploaded"));
    assertTrue (_hasStatus ("order-rules", "1"));
    // A second time: the existing status is replaced, as the history is unchanged
    aResp = _postStatusFile (aClient, WRITABLE_REPOSITORY_ID, aStatusFile, true);
    assertTrue (aResp.body ().contains ("was replaced"));
    // A status with a different history is refused
    aResp = _postStatusFile (aClient, WRITABLE_REPOSITORY_ID, _createStatusFile ("order-rules", "1"), true);
    assertTrue (aResp.body ().contains ("history items may only be added"));
  }
}
