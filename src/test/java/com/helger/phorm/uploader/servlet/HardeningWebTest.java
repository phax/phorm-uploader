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
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.Test;

import com.helger.phorm.uploader.config.CApp;
import com.helger.phorm.uploader.repo.RepositoryLoadResult;
import com.helger.phorm.uploader.repo.RepositoryRegistry;
import com.helger.photon.security.mgr.PhotonSecurityManager;

/**
 * Tests the hardening of the web application: <code>/ping</code>, <code>/ready</code>, the security
 * headers and the CSRF protection of the state changing forms.
 *
 * @author Philip Helger
 */
public final class HardeningWebTest extends AbstractWebAppTest
{
  private static final String REPOS_PAGE = "/secure?menuitem=repositories";
  private static final String PHORM_PAGE = "/secure?menuitem=phorm";
  private static final String UPLOAD_PAGE = "/secure?menuitem=upload";
  private static final String VES_STATUS_PAGE = "/secure?menuitem=ves_status";
  private static final String GROUP_PAGE = "/secure?menuitem=admin_security_usergroup";
  private static final String OTHER_LOGIN = "csrf-other@example.org";
  private static final String OTHER_PASSWORD = "Test-Passw0rd-1";
  private static final String CSRF_ERROR_TEXT = "The security token of the request is missing, invalid or expired";

  private static String _enc (final String s)
  {
    return URLEncoder.encode (s, StandardCharsets.UTF_8);
  }

  private static boolean _hasGroup (final String sName)
  {
    return PhotonSecurityManager.getUserGroupMgr ().getAllActiveUserGroups ().stream ().anyMatch (x -> sName.equals (x.getName ()));
  }

  private HttpClient _loginAdmin () throws Exception
  {
    return login (CApp.USER_ADMINISTRATOR_LOGINNAME, CApp.USER_ADMINISTRATOR_PASSWORD);
  }

  @Test
  public void testPingNeedsNoLogin () throws Exception
  {
    final HttpResponse <String> aResp = get (createClient (), "/ping");
    assertEquals (200, aResp.statusCode ());
    assertEquals ("pong", aResp.body ());
    assertTrue (aResp.headers ().firstValue ("Content-Type").orElse ("").startsWith ("text/plain"));
    assertTrue (aResp.headers ().firstValue ("Cache-Control").orElse ("").contains ("no-cache"));
  }

  @Test
  public void testReadyNeedsNoLoginAndDisclosesNothing () throws Exception
  {
    final HttpResponse <String> aResp = get (createClient (), "/ready");
    assertEquals (200, aResp.statusCode ());
    assertEquals ("{\"ready\":true}", aResp.body ());
    assertTrue (aResp.headers ().firstValue ("Content-Type").orElse ("").startsWith ("application/json"));
    assertTrue (aResp.headers ().firstValue ("Cache-Control").orElse ("").contains ("no-cache"));
  }

  @Test
  public void testAppReadinessChecks ()
  {
    assertTrue (AppReadiness.areAllChecksSuccessful ());
    assertTrue (AppReadiness.isReady ());
  }

  @Test
  public void testSecurityHeaders () throws Exception
  {
    final HttpClient aClient = createClient ();
    for (final String sPath : new String [] { "/ping",
                                              "/ready",
                                              "/public",
                                              "/secure",
                                              "/stream/css/default.min.css",
                                              "/does-not-exist" })
    {
      final HttpResponse <String> aResp = get (aClient, sPath);
      assertEquals ("nosniff",
                    aResp.headers ().firstValue ("X-Content-Type-Options").orElse (null),
                    "X-Content-Type-Options of " + sPath);
      assertEquals ("DENY", aResp.headers ().firstValue ("X-Frame-Options").orElse (null), "X-Frame-Options of " + sPath);
      assertEquals ("same-origin", aResp.headers ().firstValue ("Referrer-Policy").orElse (null), "Referrer-Policy of " + sPath);
      // Not enabled by default and never over plain HTTP
      assertNull (aResp.headers ().firstValue ("Strict-Transport-Security").orElse (null));
    }

    // The CSP of the application pages
    final String sCSP = get (aClient, "/public").headers ().firstValue ("Content-Security-Policy").orElse ("");
    assertTrue (sCSP.contains ("frame-ancestors 'none'"), sCSP);
    assertTrue (sCSP.contains ("form-action 'self'"), sCSP);
    assertTrue (sCSP.contains ("base-uri 'self'"), sCSP);
  }

  @Test
  public void testHstsOnlyIfEnabledAndHttps () throws Exception
  {
    final jakarta.servlet.http.HttpServletRequest aHttps = new org.springframework.mock.web.MockHttpServletRequest ();
    ((org.springframework.mock.web.MockHttpServletRequest) aHttps).setSecure (true);
    final jakarta.servlet.http.HttpServletRequest aHttp = new org.springframework.mock.web.MockHttpServletRequest ();
    final org.springframework.mock.web.MockHttpServletRequest aForwarded = new org.springframework.mock.web.MockHttpServletRequest ();
    aForwarded.addHeader ("X-Forwarded-Proto", "https");

    final jakarta.servlet.FilterChain aChain = (aReq, aRes) -> {};

    // Disabled: never
    org.springframework.mock.web.MockHttpServletResponse aRes = new org.springframework.mock.web.MockHttpServletResponse ();
    new SecurityHeadersFilter (false, 60).doFilter (aHttps, aRes, aChain);
    assertNull (aRes.getHeader ("Strict-Transport-Security"));

    // Enabled: only over HTTPS
    aRes = new org.springframework.mock.web.MockHttpServletResponse ();
    new SecurityHeadersFilter (true, 60).doFilter (aHttp, aRes, aChain);
    assertNull (aRes.getHeader ("Strict-Transport-Security"));

    aRes = new org.springframework.mock.web.MockHttpServletResponse ();
    new SecurityHeadersFilter (true, 60).doFilter (aHttps, aRes, aChain);
    assertEquals ("max-age=60", aRes.getHeader ("Strict-Transport-Security"));

    aRes = new org.springframework.mock.web.MockHttpServletResponse ();
    new SecurityHeadersFilter (true, 60).doFilter (aForwarded, aRes, aChain);
    assertEquals ("max-age=60", aRes.getHeader ("Strict-Transport-Security"));
    assertEquals ("nosniff", aRes.getHeader ("X-Content-Type-Options"));
  }

  @Test
  public void testRepositoriesReloadNeedsTheNonce () throws Exception
  {
    final HttpClient aClient = _loginAdmin ();

    // No nonce
    RepositoryLoadResult aBefore = RepositoryRegistry.getInstance ().getLoadResult ();
    HttpResponse <String> aResp = postWithoutNonce (aClient, REPOS_PAGE, "action=perform");
    assertTrue (aResp.body ().contains (CSRF_ERROR_TEXT));
    assertFalse (aResp.body ().contains ("was reloaded"));
    assertEquals (aBefore, RepositoryRegistry.getInstance ().getLoadResult ());
    // The failure created a new nonce
    forgetNonce (aClient);

    // Wrong nonce
    aResp = postWithoutNonce (aClient, REPOS_PAGE, "action=perform&" + _enc (NONCE_FIELD) + "=wrong");
    assertTrue (aResp.body ().contains (CSRF_ERROR_TEXT));
    assertEquals (aBefore, RepositoryRegistry.getInstance ().getLoadResult ());
    forgetNonce (aClient);

    // Correct nonce
    aResp = post (aClient, REPOS_PAGE, "action=perform");
    assertFalse (aResp.body ().contains (CSRF_ERROR_TEXT));
    assertTrue (aResp.body ().contains ("was reloaded"));
    assertTrue (aBefore != RepositoryRegistry.getInstance ().getLoadResult ());
  }

  @Test
  public void testNonceOfAnotherSessionIsRefused () throws Exception
  {
    final HttpClient aClient = _loginAdmin ();
    final String sOwnNonce = getNonce (aClient);
    // Another session of another user has another nonce
    final var aUserMgr = PhotonSecurityManager.getUserMgr ();
    if (aUserMgr.getUserOfLoginName (OTHER_LOGIN) == null)
    {
      aUserMgr.createNewUser (OTHER_LOGIN, OTHER_LOGIN, OTHER_PASSWORD, null, null, null, CApp.DEFAULT_LOCALE, null, false);
      PhotonSecurityManager.getUserGroupMgr ()
                           .assignUserToUserGroup (CApp.USERGROUP_VIEWERS_ID,
                                                   aUserMgr.getUserOfLoginName (OTHER_LOGIN).getID ());
    }
    final HttpClient aOther = login (OTHER_LOGIN, OTHER_PASSWORD);
    final String sOtherNonce = getNonce (aOther);
    assertTrue (!sOwnNonce.equals (sOtherNonce));

    final HttpResponse <String> aResp = postWithoutNonce (aClient,
                                                         REPOS_PAGE,
                                                         "action=perform&" + _enc (NONCE_FIELD) + "=" + _enc (sOtherNonce));
    assertTrue (aResp.body ().contains (CSRF_ERROR_TEXT));
    assertFalse (aResp.body ().contains ("was reloaded"));
  }

  @Test
  public void testGetNeverActs () throws Exception
  {
    final HttpClient aClient = _loginAdmin ();
    final RepositoryLoadResult aBefore = RepositoryRegistry.getInstance ().getLoadResult ();
    final HttpResponse <String> aResp = get (aClient, REPOS_PAGE + "&action=perform&" + _enc (NONCE_FIELD) + "=" + _enc (getNonce (aClient)));
    assertFalse (aResp.body ().contains ("was reloaded"));
    assertFalse (aResp.body ().contains (CSRF_ERROR_TEXT));
    assertEquals (aBefore, RepositoryRegistry.getInstance ().getLoadResult ());
  }

  @Test
  public void testProbeNeedsTheNonce () throws Exception
  {
    final HttpClient aClient = _loginAdmin ();
    HttpResponse <String> aResp = postWithoutNonce (aClient, REPOS_PAGE, "action=probe&repo=example-rules");
    assertTrue (aResp.body ().contains (CSRF_ERROR_TEXT));
    assertFalse (aResp.body ().contains ("Probe of repository"));
    forgetNonce (aClient);

    aResp = post (aClient, REPOS_PAGE, "action=probe&repo=example-rules");
    assertFalse (aResp.body ().contains (CSRF_ERROR_TEXT));
    assertTrue (aResp.body ().contains ("Probe of repository"));
  }

  @Test
  public void testPhormReloadNeedsTheNonce () throws Exception
  {
    final HttpClient aClient = _loginAdmin ();
    final int nBefore = FAKE_PHORM.getReloadRequestCount ();
    HttpResponse <String> aResp = postWithoutNonce (aClient, PHORM_PAGE, "action=reload");
    assertTrue (aResp.body ().contains (CSRF_ERROR_TEXT));
    assertEquals (nBefore, FAKE_PHORM.getReloadRequestCount ());
    forgetNonce (aClient);

    aResp = post (aClient, PHORM_PAGE, "action=reload");
    assertFalse (aResp.body ().contains (CSRF_ERROR_TEXT));
    assertEquals (nBefore + 1, FAKE_PHORM.getReloadRequestCount ());
  }

  @Test
  public void testUploadNeedsTheNonce () throws Exception
  {
    final HttpClient aClient = _loginAdmin ();
    final HttpResponse <String> aResp = postWithoutNonce (aClient,
                                                         UPLOAD_PAGE,
                                                         "repo=" +
                                                               WRITABLE_REPOSITORY_ID +
                                                               "&group=com.example&artifact=csrf&version=1.0.0&ext=xsd&do=upload");
    assertTrue (aResp.body ().contains (CSRF_ERROR_TEXT));
    // The form is shown again, with a fresh nonce
    assertTrue (aResp.body ().contains (NONCE_FIELD));
  }

  @Test
  public void testVesStatusChangeNeedsTheNonce () throws Exception
  {
    final HttpClient aClient = _loginAdmin ();
    final HttpResponse <String> aResp = postWithoutNonce (aClient,
                                                         VES_STATUS_PAGE,
                                                         "repo=" +
                                                               WRITABLE_REPOSITORY_ID +
                                                               "&group=com.example&artifact=order-rules&version=1.0.0&do=deprecate&confirm=true");
    assertTrue (aResp.body ().contains (CSRF_ERROR_TEXT));
    assertFalse (aResp.body ().contains ("was deprecated"));
  }

  @Test
  public void testWizardsNeedTheNonce () throws Exception
  {
    final HttpClient aClient = _loginAdmin ();
    for (final String sPage : new String [] { "/secure?menuitem=publish_xsd", "/secure?menuitem=publish_schematron" })
    {
      final HttpResponse <String> aResp = postWithoutNonce (aClient,
                                                           sPage,
                                                           "repo=" +
                                                                 WRITABLE_REPOSITORY_ID +
                                                                 "&group=com.example&artifact=csrfwizard&version=1.0.0&name=x&do=publish&confirm=true");
      assertTrue (aResp.body ().contains (CSRF_ERROR_TEXT), sPage);
      forgetNonce (aClient);
    }
  }

  @Test
  public void testPhotonAdminFormsStayProtected () throws Exception
  {
    final HttpClient aClient = _loginAdmin ();
    final String sGroupName = "csrf-test-group";

    // Without the nonce: nothing is created
    postWithoutNonce (aClient,
                      GROUP_PAGE,
                      "action=create&action2=save&name=" + _enc (sGroupName) + "&description=x&roles=" + CApp.ROLE_VIEWER_ID);
    assertFalse (_hasGroup (sGroupName));
    forgetNonce (aClient);

    // With the nonce: created - proves that the posted form fields are right
    final HttpResponse <String> aResp = post (aClient,
                                              GROUP_PAGE,
                                              "action=create&action2=save&name=" + _enc (sGroupName) + "&description=x&roles=" + CApp.ROLE_VIEWER_ID);
    // A successful save redirects to the list
    assertEquals (303, aResp.statusCode ());
    assertTrue (_hasGroup (sGroupName));
  }

  @Test
  public void testRawRequestWithoutCookiesIsNotLoggedIn () throws Exception
  {
    // A cross site request has the cookie of the victim only if the browser sends it; without it
    // there is no session and therefore no secure page
    final HttpResponse <String> aResp = createClient ().send (HttpRequest.newBuilder (URI.create ("http://localhost:" +
                                                                                                  getPort () +
                                                                                                  REPOS_PAGE))
                                                                         .header ("Content-Type", "application/x-www-form-urlencoded")
                                                                         .POST (HttpRequest.BodyPublishers.ofString ("action=perform"))
                                                                         .build (),
                                                              HttpResponse.BodyHandlers.ofString ());
    assertTrue (aResp.body ().contains ("validate-login-credentials"));
    assertFalse (aResp.body ().contains ("was reloaded"));
  }

  @Test
  public void testBrowseWhileTheRepositoriesAreReloaded () throws Exception
  {
    // Smoke test: the Browse page reads under the registry lock, so a reload waits for the read and
    // the page never sees a closed storage. The lock itself is tested deterministically in
    // RepositoryRegistryLockTest; this test also passes without the lock for a localfs repository.
    final HttpClient aAdmin = _loginAdmin ();
    final var aUserMgr = PhotonSecurityManager.getUserMgr ();
    if (aUserMgr.getUserOfLoginName (OTHER_LOGIN) == null)
    {
      aUserMgr.createNewUser (OTHER_LOGIN, OTHER_LOGIN, OTHER_PASSWORD, null, null, null, CApp.DEFAULT_LOCALE, null, false);
      PhotonSecurityManager.getUserGroupMgr ()
                           .assignUserToUserGroup (CApp.USERGROUP_VIEWERS_ID,
                                                   aUserMgr.getUserOfLoginName (OTHER_LOGIN).getID ());
    }
    final HttpClient aViewer = login (OTHER_LOGIN, OTHER_PASSWORD);

    final java.util.concurrent.atomic.AtomicBoolean aStop = new java.util.concurrent.atomic.AtomicBoolean (false);
    final java.util.concurrent.atomic.AtomicReference <Throwable> aFailure = new java.util.concurrent.atomic.AtomicReference <> ();
    final Thread aReloader = new Thread ( () -> {
      try
      {
        while (!aStop.get ())
          RepositoryRegistry.getInstance ().reload ();
      }
      catch (final RuntimeException ex)
      {
        aFailure.set (ex);
      }
    });
    aReloader.start ();
    try
    {
      for (int i = 0; i < 40; i++)
      {
        final HttpResponse <String> aResp = get (aViewer,
                                                 "/secure?menuitem=browse&repo=example-rules&group=com.example&artifact=order");
        assertEquals (200, aResp.statusCode ());
        assertTrue (aResp.body ().contains ("com.example:order:1"), "Round " + i);
        assertFalse (aResp.body ().contains ("could not be opened"), "Round " + i);
      }
    }
    finally
    {
      aStop.set (true);
      aReloader.join ();
    }
    assertNull (aFailure.get ());
    assertNotNull (aAdmin);
  }

  @Test
  public void testDefaultPasswordRefusalDecision ()
  {
    assertTrue (AppWebAppListener.shouldRefuseStart (true, true, true));
    assertFalse (AppWebAppListener.shouldRefuseStart (false, true, true));
    assertFalse (AppWebAppListener.shouldRefuseStart (true, false, true));
    assertFalse (AppWebAppListener.shouldRefuseStart (true, true, false));
  }
}
