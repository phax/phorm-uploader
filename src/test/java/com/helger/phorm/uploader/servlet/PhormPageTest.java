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

import java.net.http.HttpClient;
import java.net.http.HttpResponse;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.helger.phorm.uploader.config.CApp;
import com.helger.phorm.uploader.phorm.FakePhorm;
import com.helger.phorm.uploader.ui.secure.CMenuSecure;
import com.helger.photon.security.mgr.PhotonSecurityManager;
import com.helger.photon.security.user.IUser;
import com.helger.photon.security.user.IUserManager;

/**
 * Tests the page "phorm status", the phorm line on the start page and the base VES suggestions of
 * the wizards, against a fake phorm.
 *
 * @author Philip Helger
 */
public final class PhormPageTest extends AbstractWebAppTest
{
  private static final String VIEWER_LOGIN = "phorm-viewer@example.org";
  private static final String UPLOADER_LOGIN = "phorm-uploader@example.org";
  private static final String UPLOADER_ONLY_LOGIN = "phorm-uploader-only@example.org";
  private static final String PASSWORD = "Test-Passw0rd-1";
  private static final String PAGE = "/secure?menuitem=" + CMenuSecure.MENU_PHORM;
  private static final String START = "/secure?menuitem=" + CMenuSecure.MENU_START;
  private static final String XSD_WIZARD = "/secure?menuitem=" + CMenuSecure.MENU_PUBLISH_XSD;
  private static final String SCH_WIZARD = "/secure?menuitem=" + CMenuSecure.MENU_PUBLISH_SCHEMATRON;
  private static final String LOGIN_SCREEN_TEXT = "validate-login-credentials";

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
      PhotonSecurityManager.getUserGroupMgr ().assignUserToUserGroup (CApp.USERGROUP_VIEWERS_ID, aUploader.getID ());
      PhotonSecurityManager.getUserGroupMgr ().assignUserToUserGroup (CApp.USERGROUP_UPLOADERS_ID, aUploader.getID ());
      PhotonSecurityManager.getUserGroupMgr ().assignUserToUserGroup (CApp.USERGROUP_PUBLISHERS_ID, aUploader.getID ());
    }
    if (aUserMgr.getUserOfLoginName (UPLOADER_ONLY_LOGIN) == null)
    {
      // Has the role uploader but not the role publisher
      final IUser aUploaderOnly = aUserMgr.createNewUser (UPLOADER_ONLY_LOGIN,
                                                          UPLOADER_ONLY_LOGIN,
                                                          PASSWORD,
                                                          null,
                                                          null,
                                                          null,
                                                          CApp.DEFAULT_LOCALE,
                                                          null,
                                                          false);
      assertNotNull (aUploaderOnly);
      PhotonSecurityManager.getUserGroupMgr ().assignUserToUserGroup (CApp.USERGROUP_VIEWERS_ID, aUploaderOnly.getID ());
      PhotonSecurityManager.getUserGroupMgr ().assignUserToUserGroup (CApp.USERGROUP_UPLOADERS_ID, aUploaderOnly.getID ());
    }
    FAKE_PHORM.setReady (true);
  }

  @Test
  public void testAnonymousSeesNothing () throws Exception
  {
    final HttpClient aClient = createClient ();
    HttpResponse <String> aResp = get (aClient, PAGE);
    assertTrue (aResp.body ().contains (LOGIN_SCREEN_TEXT));
    assertFalse (aResp.body ().contains ("phorm version"));

    final int nBefore = FAKE_PHORM.getReloadRequestCount ();
    aResp = post (aClient, PAGE, "action=reload");
    assertTrue (aResp.body ().contains (LOGIN_SCREEN_TEXT));
    assertEquals (nBefore, FAKE_PHORM.getReloadRequestCount ());
  }

  @Test
  public void testViewerSeesStatusButCannotReload () throws Exception
  {
    final HttpClient aClient = login (VIEWER_LOGIN, PASSWORD);
    HttpResponse <String> aResp = get (aClient, PAGE);
    assertEquals (200, aResp.statusCode ());
    assertTrue (aResp.body ().contains ("Ready"));
    assertTrue (aResp.body ().contains ("phorm version"));
    assertTrue (aResp.body ().contains ("2.3"));
    assertTrue (aResp.body ().contains ("upload-rules"));
    assertFalse (aResp.body ().contains ("Reload phorm</"));
    // No secrets
    assertFalse (aResp.body ().contains (FakePhorm.ADMIN_TOKEN));

    // A forged POST is refused
    final int nBefore = FAKE_PHORM.getReloadRequestCount ();
    aResp = post (aClient, PAGE, "action=reload");
    assertTrue (aResp.body ().contains ("You need the role"));
    assertEquals (nBefore, FAKE_PHORM.getReloadRequestCount ());

    // The start page shows the phorm line
    aResp = get (aClient, START);
    assertTrue (aResp.body ().contains ("phorm: Ready"));
  }

  @Test
  public void testUploaderWithoutPublisherRoleCannotReload () throws Exception
  {
    final HttpClient aClient = login (UPLOADER_ONLY_LOGIN, PASSWORD);
    HttpResponse <String> aResp = get (aClient, PAGE);
    assertEquals (200, aResp.statusCode ());
    assertFalse (aResp.body ().contains ("Reload phorm</"));

    final int nBefore = FAKE_PHORM.getReloadRequestCount ();
    aResp = post (aClient, PAGE, "action=reload");
    assertTrue (aResp.body ().contains ("You need the role"));
    assertEquals (nBefore, FAKE_PHORM.getReloadRequestCount ());
  }

  @Test
  public void testPublisherCanReload () throws Exception
  {
    final HttpClient aClient = login (UPLOADER_LOGIN, PASSWORD);
    HttpResponse <String> aResp = get (aClient, PAGE);
    assertTrue (aResp.body ().contains ("Reload phorm"));

    final int nBefore = FAKE_PHORM.getReloadRequestCount ();
    aResp = post (aClient, PAGE, "action=reload");
    assertEquals (nBefore + 1, FAKE_PHORM.getReloadRequestCount ());
    assertTrue (aResp.body ().contains ("Added VESIDs"));
    assertTrue (aResp.body ().contains ("com.example:order:1"));
    assertTrue (aResp.body ().contains ("Removed VESIDs"));
    assertTrue (aResp.body ().contains ("com.example:old:1"));
    assertTrue (aResp.body ().contains ("Last reload by this application"));
    assertFalse (aResp.body ().contains (FakePhorm.ADMIN_TOKEN));
  }

  @Test
  public void testPageAndReloadAreAvailableInGerman () throws Exception
  {
    final HttpClient aClient = login (UPLOADER_LOGIN, PASSWORD);
    try
    {
      HttpResponse <String> aResp = get (aClient, PAGE + "&locale=de_DE");
      assertEquals (200, aResp.statusCode ());
      assertTrue (aResp.body ().contains ("Bereit"), aResp.body ());
      assertTrue (aResp.body ().contains ("phorm ist bereit"), aResp.body ());
      assertTrue (aResp.body ().contains ("phorm-Version"), aResp.body ());
      assertTrue (aResp.body ().contains ("Repositories aus Sicht von phorm"), aResp.body ());
      assertTrue (aResp.body ().contains ("phorm neu laden"), aResp.body ());
      assertFalse (aResp.body ().contains ("phorm version"));
      assertFalse (aResp.body ().contains ("phorm is ready"));

      final int nBefore = FAKE_PHORM.getReloadRequestCount ();
      aResp = post (aClient, PAGE, "action=reload");
      assertEquals (nBefore + 1, FAKE_PHORM.getReloadRequestCount ());
      assertTrue (aResp.body ().contains ("phorm hat seine Repositories neu geladen"), aResp.body ());
      assertTrue (aResp.body ().contains ("Hinzugefügte VESIDs"), aResp.body ());
      assertTrue (aResp.body ().contains ("Entfernte VESIDs"), aResp.body ());
      assertTrue (aResp.body ().contains ("Letztes Neuladen durch diese Anwendung"), aResp.body ());
      assertFalse (aResp.body ().contains ("Added VESIDs"));
    }
    finally
    {
      final HttpResponse <String> aResp = get (aClient, PAGE + "&locale=en_GB");
      assertTrue (aResp.body ().contains ("phorm version"));
      assertFalse (aResp.body ().contains ("phorm-Version"));
    }
  }

  @Test
  public void testStartingIsNotAnError () throws Exception
  {
    FAKE_PHORM.setReady (false);
    final HttpClient aClient = login (VIEWER_LOGIN, PASSWORD);
    final HttpResponse <String> aResp = get (aClient, PAGE);
    assertTrue (aResp.body ().contains ("Starting"));
    assertTrue (aResp.body ().contains ("loads its rules in the background"));
  }

  @Test
  public void testWizardsOfferTheBuiltInRuleSets () throws Exception
  {
    final HttpClient aClient = login (UPLOADER_LOGIN, PASSWORD);
    for (final String sPage : new String [] { XSD_WIZARD, SCH_WIZARD })
    {
      final HttpResponse <String> aResp = get (aClient, sPage);
      assertEquals (200, aResp.statusCode ());
      // A searchable select list with the groups of the rule sets that are offered
      assertTrue (aResp.body ().contains ("<optgroup label=\"built into phorm\">"), sPage);
      assertTrue (aResp.body ().contains ("<optgroup label=\"this repository\">"), sPage);
      assertTrue (aResp.body ().contains (FakePhorm.BUILTIN_VESID), sPage);
      // Not the deprecated one and not the one of an external repository
      assertFalse (aResp.body ().contains (FakePhorm.BUILTIN_DEPRECATED_VESID), sPage);
      assertFalse (aResp.body ().contains ("value=\"" + FakePhorm.EXTERNAL_VESID + "\""), sPage);
      // A VES of the repository
      assertTrue (aResp.body ().contains ("com.example:order:1"), sPage);
    }
  }
}
