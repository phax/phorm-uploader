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
package com.helger.phorm.uploader.phorm;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicInteger;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

/**
 * A minimal fake of a phorm instance on a local port: <code>/ping</code>, <code>/ready</code>,
 * <code>/api/get/version</code>, <code>/api/get/vesids</code>, <code>/api/admin/repositories</code>
 * and <code>/api/admin/repositories/reload</code> (with <code>X-Token</code> check).
 *
 * @author Philip Helger
 */
public final class FakePhorm implements AutoCloseable
{
  public static final String ADMIN_TOKEN = "fake-admin-secret";
  public static final String BUILTIN_VESID = "eu.test.builtin:invoice:2026.1";
  public static final String BUILTIN_DEPRECATED_VESID = "eu.test.builtin:invoice:2025.1";
  public static final String EXTERNAL_VESID = "com.example:external:1.0.0";

  private final HttpServer m_aServer;
  private volatile boolean m_bReady = true;
  private volatile int m_nPadding = 0;
  private volatile String m_sReloadResponse = "{\"success\":true,\"added\":[\"com.example:order:1.0.0\"],\"removed\":[\"com.example:old:1.0.0\"],\"errors\":[]}";
  private final AtomicInteger m_aVESIDRequests = new AtomicInteger ();
  private final AtomicInteger m_aReloadRequests = new AtomicInteger ();

  public FakePhorm () throws IOException
  {
    m_aServer = HttpServer.create (new InetSocketAddress ("127.0.0.1", 0), 0);
    m_aServer.createContext ("/ping", x -> _send (x, 200, "text/plain", "pong"));
    m_aServer.createContext ("/ready", x -> {
      if (m_bReady)
        _send (x, 200, "application/json", "{\"ready\":true}");
      else
        _send (x, 503, "application/json", "{\"ready\":false}");
    });
    m_aServer.createContext ("/api/get/version", x -> {
      final String sAccept = x.getRequestHeaders ().getFirst ("Accept");
      if (sAccept != null && sAccept.contains ("text/plain"))
        _send (x, 200, "text/plain", "2.3");
      else
        _send (x, 200, "application/json", "{\"major\":2,\"minor\":3}");
    });
    m_aServer.createContext ("/api/get/vesids", x -> {
      m_aVESIDRequests.incrementAndGet ();
      final StringBuilder aSB = new StringBuilder ();
      aSB.append ("{\"vesids\":[");
      aSB.append ("{\"vesid\":\"" + BUILTIN_VESID + "\",\"name\":\"Built-in invoice\",\"deprecated\":false,\"latest\":true},");
      aSB.append ("{\"vesid\":\"" + BUILTIN_DEPRECATED_VESID + "\",\"name\":\"Built-in invoice old\",\"deprecated\":true,\"latest\":false},");
      aSB.append ("{\"vesid\":\"" + EXTERNAL_VESID + "\",\"name\":\"External\",\"deprecated\":false,\"latest\":true,\"repository\":\"upload-rules\"}");
      aSB.append ("]");
      if (m_nPadding > 0)
        aSB.append (",\"padding\":\"").append ("x".repeat (m_nPadding)).append ("\"");
      aSB.append ("}");
      _send (x, 200, "application/json", aSB.toString ());
    });
    m_aServer.createContext ("/api/admin/repositories/reload", x -> {
      if (!ADMIN_TOKEN.equals (x.getRequestHeaders ().getFirst ("X-Token")))
      {
        _send (x, 401, "application/json", "{\"success\":false}");
        return;
      }
      m_aReloadRequests.incrementAndGet ();
      _send (x, 200, "application/json", m_sReloadResponse);
    });
    m_aServer.createContext ("/api/admin/repositories", x -> {
      if (!x.getRequestURI ().getPath ().equals ("/api/admin/repositories"))
      {
        _send (x, 404, "text/plain", "not found");
        return;
      }
      if (!ADMIN_TOKEN.equals (x.getRequestHeaders ().getFirst ("X-Token")))
      {
        _send (x, 401, "application/json", "{\"success\":false}");
        return;
      }
      _send (x,
             200,
             "application/json",
             "{\"configFile\":\"/opt/phorm/repositories.xml\",\"loadDateTime\":\"2026-11-27T10:15:30.123+01:00\",\"repositories\":[{\"id\":\"upload-rules\",\"vesCount\":1}],\"vesids\":[]}");
    });
    m_aServer.start ();
  }

  private static void _send (final HttpExchange aExchange,
                             final int nStatus,
                             final String sContentType,
                             final String sBody) throws IOException
  {
    final byte [] aBytes = sBody.getBytes (StandardCharsets.UTF_8);
    aExchange.getResponseHeaders ().add ("Content-Type", sContentType + "; charset=UTF-8");
    aExchange.sendResponseHeaders (nStatus, aBytes.length);
    try (final OutputStream aOS = aExchange.getResponseBody ())
    {
      aOS.write (aBytes);
    }
  }

  public String getBaseURL ()
  {
    return "http://127.0.0.1:" + m_aServer.getAddress ().getPort ();
  }

  public void setReady (final boolean bReady)
  {
    m_bReady = bReady;
  }

  public void setPadding (final int nPadding)
  {
    m_nPadding = nPadding;
  }

  public void setReloadResponse (final String sResponse)
  {
    m_sReloadResponse = sResponse;
  }

  public int getVESIDRequestCount ()
  {
    return m_aVESIDRequests.get ();
  }

  public int getReloadRequestCount ()
  {
    return m_aReloadRequests.get ();
  }

  public void stop ()
  {
    m_aServer.stop (0);
  }

  public void close ()
  {
    stop ();
  }
}
