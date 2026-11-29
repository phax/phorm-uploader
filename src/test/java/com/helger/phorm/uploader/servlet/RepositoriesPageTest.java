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
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.http.HttpClient;
import java.net.http.HttpResponse;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.helger.phorm.uploader.config.CApp;
import com.helger.phorm.uploader.repo.RepositoryLoadResult;
import com.helger.phorm.uploader.repo.RepositoryRegistry;
import com.helger.phorm.uploader.ui.secure.CMenuSecure;
import com.helger.photon.security.mgr.PhotonSecurityManager;
import com.helger.photon.security.user.IUser;
import com.helger.photon.security.user.IUserManager;

/**
 * Tests the repositories page: it needs a login, shows the repositories of the repository
 * configuration to every user and the reload to administrators only.
 *
 * @author Philip Helger
 */
public final class RepositoriesPageTest extends AbstractWebAppTest
{
  private static final String VIEWER_LOGIN = "repo-viewer@example.org";
  private static final String PASSWORD = "Test-Passw0rd-1";
  private static final String PAGE = "/secure?menuitem=" + CMenuSecure.MENU_REPOSITORIES;
  private static final String RELOAD_BUTTON_TEXT = "Reload the repository configuration";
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
  }

  @Test
  public void testAnonymousSeesNothing () throws Exception
  {
    final HttpResponse <String> aResp = get (createClient (), PAGE);
    assertTrue (aResp.body ().contains (LOGIN_SCREEN_TEXT));
    assertFalse (aResp.body ().contains ("example-rules"));
    assertFalse (aResp.body ().contains (RELOAD_BUTTON_TEXT));
  }

  @Test
  public void testRepositoryRegistryIsLoadedOnStartup ()
  {
    assertEquals (2, RepositoryRegistry.getInstance ().getLoadResult ().getAllEntries ().size ());
    assertTrue (RepositoryRegistry.getInstance ().getLoadResult ().getEntryOfID ("example-rules").isOpen ());
  }

  @Test
  public void testViewerSeesRepositoriesButCannotReload () throws Exception
  {
    final HttpClient aClient = login (VIEWER_LOGIN, PASSWORD);

    final HttpResponse <String> aResp = get (aClient, PAGE);
    assertEquals (200, aResp.statusCode ());
    assertTrue (aResp.body ().contains ("example-rules"));
    assertTrue (aResp.body ().contains ("localfs"));
    assertTrue (aResp.body ().contains ("(read-only)"));
    assertFalse (aResp.body ().contains (RELOAD_BUTTON_TEXT));

    // A forged reload request is refused
    final HttpResponse <String> aReload = post (aClient, PAGE, "action=perform");
    assertTrue (aReload.body ().contains ("Only administrators can reload"));
    assertFalse (aReload.body ().contains ("was reloaded"));
  }

  @Test
  public void testAdministratorCanReload () throws Exception
  {
    final HttpClient aClient = login (CApp.USER_ADMINISTRATOR_LOGINNAME, CApp.USER_ADMINISTRATOR_PASSWORD);

    final HttpResponse <String> aResp = get (aClient, PAGE);
    assertEquals (200, aResp.statusCode ());
    assertTrue (aResp.body ().contains ("example-rules"));
    assertTrue (aResp.body ().contains (RELOAD_BUTTON_TEXT));

    // A GET never reloads
    final HttpResponse <String> aGet = get (aClient, PAGE + "&action=perform");
    assertFalse (aGet.body ().contains ("was reloaded"));

    final RepositoryLoadResult aBefore = RepositoryRegistry.getInstance ().getLoadResult ();
    final HttpResponse <String> aReload = post (aClient, PAGE, "action=perform");
    assertTrue (aReload.body ().contains ("The repository configuration was reloaded: 2 repositories."));
    final RepositoryLoadResult aAfter = RepositoryRegistry.getInstance ().getLoadResult ();
    assertNotSame (aBefore, aAfter);
    assertTrue (aAfter.getEntryOfID ("example-rules").isOpen ());
  }
}
