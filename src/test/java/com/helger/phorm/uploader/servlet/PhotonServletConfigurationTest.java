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
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;

import com.helger.phorm.uploader.PhormUploaderApplication;

/**
 * Phase 0 smoke test: the ph-oton parts are wired into the embedded servlet container.
 *
 * @author Philip Helger
 */
@SpringBootTest (classes = PhormUploaderApplication.class, webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
public final class PhotonServletConfigurationTest
{
  static
  {
    try
    {
      // The ph-oton data path must be set before the context starts
      System.setProperty ("global.datapath", Files.createTempDirectory ("phorm-uploader-test").toString () + "/");
    }
    catch (final IOException ex)
    {
      throw new IllegalStateException (ex);
    }
  }

  @LocalServerPort
  private int m_nPort;

  private HttpResponse <String> _get (final String sPath) throws Exception
  {
    final HttpClient aClient = HttpClient.newBuilder ().followRedirects (HttpClient.Redirect.NEVER).build ();
    return aClient.send (HttpRequest.newBuilder (URI.create ("http://localhost:" + m_nPort + sPath)).GET ().build (),
                         HttpResponse.BodyHandlers.ofString ());
  }

  @Test
  public void testPublicPage () throws Exception
  {
    final HttpResponse <String> aResp = _get ("/public");
    assertEquals (200, aResp.statusCode ());
    assertTrue (aResp.body ().contains ("Upload and manage artefacts"));
  }

  @Test
  public void testSecurePageShowsLoginOnly () throws Exception
  {
    final HttpResponse <String> aResp = _get ("/secure");
    assertEquals (200, aResp.statusCode ());
    assertTrue (aResp.body ().contains ("validate-login-credentials"));
    assertTrue (!aResp.body ().contains ("Welcome to the phorm-uploader"));
  }

  @Test
  public void testStaticResourceStream () throws Exception
  {
    assertEquals (200, _get ("/stream/ph-oton/uicore-jquery.min.js").statusCode ());
  }
}
