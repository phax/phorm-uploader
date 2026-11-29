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
import com.helger.phorm.uploader.ui.secure.CMenuSecure;
import com.helger.photon.security.mgr.PhotonSecurityManager;
import com.helger.photon.security.user.IUser;
import com.helger.photon.security.user.IUserManager;

/**
 * Tests the browse page and the probe on the repositories page: both need a login and a viewer can
 * use them.
 *
 * @author Philip Helger
 */
public final class BrowsePageTest extends AbstractWebAppTest
{
  private static final String VIEWER_LOGIN = "browse-viewer@example.org";
  private static final String PASSWORD = "Test-Passw0rd-1";
  private static final String PAGE = "/secure?menuitem=" + CMenuSecure.MENU_BROWSE;
  private static final String REPOS_PAGE = "/secure?menuitem=" + CMenuSecure.MENU_REPOSITORIES;
  private static final String LOGIN_SCREEN_TEXT = "validate-login-credentials";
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

  @Test
  public void testAnonymousSeesNothing () throws Exception
  {
    final HttpClient aClient = createClient ();
    for (final String sURL : new String [] { PAGE,
                                              PAGE + "&repo=example-rules&group=com.example&artifact=order",
                                              PAGE + "&repo=example-rules&coordinate=com.example:order:1&ext=.ves" })
    {
      final HttpResponse <String> aResp = get (aClient, sURL);
      assertTrue (aResp.body ().contains (LOGIN_SCREEN_TEXT), sURL);
      assertFalse (aResp.body ().contains (HASH), sURL);
      assertFalse (aResp.body ().contains ("com.example:order:1"), sURL);
    }
    final HttpResponse <String> aProbe = post (aClient, REPOS_PAGE, "action=probe&repo=example-rules");
    assertTrue (aProbe.body ().contains (LOGIN_SCREEN_TEXT));
    assertFalse (aProbe.body ().contains ("Probe of repository"));
  }

  @Test
  public void testViewerCanBrowse () throws Exception
  {
    final HttpClient aClient = login (VIEWER_LOGIN, PASSWORD);

    // Top level groups of the repository with a top-level ToC
    HttpResponse <String> aResp = get (aClient, PAGE);
    assertEquals (200, aResp.statusCode ());
    assertTrue (aResp.body ().contains ("example-rules"));
    assertTrue (aResp.body ().contains ("Top level groups"));
    assertTrue (aResp.body ().contains ("group=com\""));

    // Artifacts of a group
    aResp = get (aClient, PAGE + "&repo=example-rules&group=com.example");
    assertTrue (aResp.body ().contains ("Artifact: "));
    for (final String sArtifact : new String [] { "order", "order-rules", "order-sch", "order-xsd" })
      assertTrue (aResp.body ().contains ("artifact=" + sArtifact + "\""), sArtifact);

    // Versions of an artefact
    aResp = get (aClient, PAGE + "&repo=example-rules&group=com.example&artifact=order");
    assertTrue (aResp.body ().contains ("com.example:order:1"));
    assertTrue (aResp.body ().contains ("Release"));
    assertTrue (aResp.body ().contains ("latest release"));

    // An artefact that does not exist
    aResp = get (aClient, PAGE + "&repo=example-rules&group=com.example&artifact=nothing");
    assertTrue (aResp.body ().contains ("contains no version of"));

    // Look up an artefact - by GET and by POST
    aResp = get (aClient, PAGE + "&repo=example-rules&coordinate=com.example:order:1&ext=.ves");
    assertTrue (aResp.body ().contains (HASH));
    assertTrue (aResp.body ().contains ("SHA-256 (stored)"));
    aResp = post (aClient, PAGE, "repo=example-rules&coordinate=com.example:order:1&ext=ves");
    assertTrue (aResp.body ().contains (HASH));
    aResp = get (aClient, PAGE + "&repo=example-rules&coordinate=com.example:order:1&ext=.xsd");
    assertFalse (aResp.body ().contains (HASH));
    assertTrue (aResp.body ().contains ("Exists"));

    // Invalid input is reported, not thrown
    aResp = get (aClient, PAGE + "&repo=example-rules&coordinate=nonsense&ext=.ves");
    assertEquals (200, aResp.statusCode ());
    assertTrue (aResp.body ().contains ("is not a valid coordinate"));
    aResp = get (aClient, PAGE + "&repo=example-rules&coordinate=com.example:order:1&ext=");
    assertTrue (aResp.body ().contains (HASH));
    // Unknown repository falls back to the first one
    aResp = get (aClient, PAGE + "&repo=unknown");
    assertEquals (200, aResp.statusCode ());
    assertTrue (aResp.body ().contains ("Top level groups"));
  }

  @Test
  public void testViewerCanProbe () throws Exception
  {
    final HttpClient aClient = login (VIEWER_LOGIN, PASSWORD);

    // A GET never probes
    HttpResponse <String> aResp = get (aClient, REPOS_PAGE + "&action=probe&repo=example-rules");
    assertFalse (aResp.body ().contains ("Probe of repository"));

    aResp = post (aClient, REPOS_PAGE, "action=probe&repo=example-rules");
    assertEquals (200, aResp.statusCode ());
    assertTrue (aResp.body ().contains ("Probe of repository"));
    assertTrue (aResp.body ().contains ("The top-level table of contents was read."));

    aResp = post (aClient, REPOS_PAGE, "action=probe&repo=unknown");
    assertTrue (aResp.body ().contains ("The repository to probe does not exist."));
  }
}
