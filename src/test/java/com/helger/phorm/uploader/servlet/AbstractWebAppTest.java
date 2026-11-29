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

import java.io.IOException;
import java.net.CookieManager;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;

import com.helger.phorm.uploader.PhormUploaderApplication;
import com.helger.phorm.uploader.phorm.FakePhorm;
import com.helger.phorm.uploader.repo.TestRepositories;

/**
 * Base class for tests that run against the complete web application on a random port. All
 * subclasses share one Spring context and therefore one ph-oton data directory.
 *
 * @author Philip Helger
 */
@SpringBootTest (classes = PhormUploaderApplication.class, webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
public abstract class AbstractWebAppTest
{
  /** The ID of the writable repository of the web tests; a copy of the example repository */
  protected static final String WRITABLE_REPOSITORY_ID = "upload-rules";

  /** The fake phorm that the application of the web tests is connected to */
  protected static final FakePhorm FAKE_PHORM;

  static
  {
    try
    {
      // The ph-oton data path must be set before the context starts
      System.setProperty ("global.datapath", Files.createTempDirectory ("phorm-uploader-test").toString () + "/");
      // The repository configuration must be set before the context starts: the read-only example
      // repository and a writable copy of it (see WRITABLE_REPOSITORY_ID)
      final Path aTempDir = Files.createTempDirectory ("phorm-uploader-test-repos");
      final Path aWritable = aTempDir.resolve ("upload-rules");
      TestRepositories.copyExampleRepository (aWritable);
      final Path aConfig = aTempDir.resolve ("repositories.xml");
      TestRepositories.writeWebConfig (aConfig, aWritable);
      System.setProperty ("phorm.uploader.repository.config", aConfig.toString ());

      // A fake phorm, which reads the writable repository
      FAKE_PHORM = new FakePhorm ();
      System.setProperty ("phorm.uploader.phorm.url", FAKE_PHORM.getBaseURL ());
      System.setProperty ("phorm.uploader.phorm.admin-token", FakePhorm.ADMIN_TOKEN);
      System.setProperty ("phorm.uploader.phorm.repositories", WRITABLE_REPOSITORY_ID);
      System.setProperty ("phorm.uploader.phorm.cache-ms", "0");
    }
    catch (final IOException ex)
    {
      throw new IllegalStateException (ex);
    }
  }

  @LocalServerPort
  private int m_nPort;

  private final List <HttpClient> m_aLoggedInClients = new ArrayList <> ();

  /**
   * @return The port the web application listens on.
   */
  protected final int getPort ()
  {
    return m_nPort;
  }

  /**
   * A user that is logged in cannot log in a second time. All tests share one application, so every
   * session created by {@link #login(String, String)} is logged out after the test.
   */
  @AfterEach
  public final void logoutAllClients () throws Exception
  {
    for (final HttpClient aClient : m_aLoggedInClients)
      get (aClient, "/logout");
    m_aLoggedInClients.clear ();
  }

  /**
   * @return A new HTTP client with its own cookie store (= its own session) that does not follow
   *         redirects.
   */
  protected static HttpClient createClient ()
  {
    return HttpClient.newBuilder ().cookieHandler (new CookieManager ()).followRedirects (HttpClient.Redirect.NEVER).build ();
  }

  protected final HttpResponse <String> get (final HttpClient aClient, final String sPath) throws Exception
  {
    return aClient.send (HttpRequest.newBuilder (URI.create ("http://localhost:" + m_nPort + sPath)).GET ().build (),
                         HttpResponse.BodyHandlers.ofString ());
  }

  protected final HttpResponse <String> post (final HttpClient aClient,
                                              final String sPath,
                                              final String sFormBody) throws Exception
  {
    return aClient.send (HttpRequest.newBuilder (URI.create ("http://localhost:" + m_nPort + sPath))
                                    .header ("Content-Type", "application/x-www-form-urlencoded")
                                    .POST (HttpRequest.BodyPublishers.ofString (sFormBody))
                                    .build (),
                         HttpResponse.BodyHandlers.ofString ());
  }

  /**
   * @return A new HTTP client with a session that is logged in to the secure application.
   */
  protected final HttpClient login (final String sLoginName, final String sPassword) throws Exception
  {
    final HttpClient ret = createClient ();
    post (ret,
          "/secure",
          "login-action=validate-login-credentials&userid=" +
                URLEncoder.encode (sLoginName, StandardCharsets.UTF_8) +
                "&password=" +
                URLEncoder.encode (sPassword, StandardCharsets.UTF_8));
    m_aLoggedInClients.add (ret);
    return ret;
  }
}
