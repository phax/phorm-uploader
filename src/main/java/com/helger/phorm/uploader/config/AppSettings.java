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
package com.helger.phorm.uploader.config;

import java.time.Duration;
import java.util.LinkedHashSet;
import java.util.Set;

import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

import com.helger.annotation.concurrent.Immutable;
import com.helger.base.CGlobal;
import com.helger.base.debug.GlobalDebug;
import com.helger.config.ConfigFactory;
import com.helger.config.IConfig;

/**
 * Typed access to the application settings as contained in the <code>application.properties</code>
 * file, in system properties or in environment variables.
 *
 * @author Philip Helger
 */
@Immutable
public final class AppSettings
{
  private AppSettings ()
  {}

  @NonNull
  public static IConfig getConfig ()
  {
    return ConfigFactory.getDefaultConfig ();
  }

  @Nullable
  public static String getGlobalDebug ()
  {
    return getConfig ().getAsString ("global.debug");
  }

  @Nullable
  public static String getGlobalProduction ()
  {
    return getConfig ().getAsString ("global.production");
  }

  @Nullable
  public static String getDataPath ()
  {
    return getConfig ().getAsString ("global.datapath");
  }

  public static boolean isCheckFileAccess ()
  {
    return getConfig ().getAsBoolean ("webapp.checkfileaccess", false);
  }

  public static boolean isTestVersion ()
  {
    return getConfig ().getAsBoolean ("webapp.testversion", GlobalDebug.isDebugMode ());
  }

  /**
   * @return The initial password of the predefined administrator user, as used when the user is
   *         created the first time. May be <code>null</code> or empty if not configured.
   */
  @Nullable
  public static String getInitialAdminPassword ()
  {
    return getConfig ().getAsString ("phorm.uploader.admin.initial-password");
  }

  /**
   * @return The path to the ph-diver repository configuration file that defines the repositories
   *         the application works with. May be <code>null</code> or empty if not configured.
   */
  @Nullable
  public static String getRepositoryConfigFile ()
  {
    return getConfig ().getAsString ("phorm.uploader.repository.config");
  }

  /**
   * @return The maximum duration in milliseconds of probing a repository. Defaults to 10000.
   */
  public static long getRepositoryProbeTimeoutMillis ()
  {
    return getConfig ().getAsLong ("phorm.uploader.repository.probe-timeout-ms", 10_000L);
  }

  /** The default maximum size of an uploaded file in bytes: 10 MB */
  public static final long DEFAULT_UPLOAD_MAX_SIZE = 10L * CGlobal.BYTES_PER_MEGABYTE;
  /** The maximum number of files that can be validated in one request */
  public static final int MAX_VALIDATE_FILES = 5;

  /**
   * @return The maximum size of a single uploaded file in bytes. Defaults to 10 MB. Values &le; 0
   *         are ignored.
   */
  public static long getUploadMaxSize ()
  {
    final long ret = getConfig ().getAsLong ("phorm.uploader.upload.max-size", DEFAULT_UPLOAD_MAX_SIZE);
    return ret > 0 ? ret : DEFAULT_UPLOAD_MAX_SIZE;
  }

  /**
   * @return The maximum duration in milliseconds to wait for the write lock of a repository.
   *         Defaults to 30000.
   */
  public static long getUploadLockTimeoutMillis ()
  {
    return getConfig ().getAsLong ("phorm.uploader.upload.lock-timeout-ms", 30_000L);
  }

  /** The default maximum number of bytes of all entries of a ZIP together: 50 MB, as in phive */
  public static final long DEFAULT_ZIP_MAX_UNZIPPED_SIZE = 50L * CGlobal.BYTES_PER_MEGABYTE;
  /** The default maximum number of entries of a ZIP: 10000, as in phive */
  public static final int DEFAULT_ZIP_MAX_ENTRY_COUNT = 10_000;

  /**
   * @return The maximum number of bytes of all entries of an uploaded ZIP together. Defaults to
   *         50 MB, like the default of phive when it loads the ZIP. Values &le; 0 are ignored.
   */
  public static long getUploadZipMaxUnzippedSize ()
  {
    final long ret = getConfig ().getAsLong ("phorm.uploader.upload.zip.max-unzipped-size",
                                             DEFAULT_ZIP_MAX_UNZIPPED_SIZE);
    return ret > 0 ? ret : DEFAULT_ZIP_MAX_UNZIPPED_SIZE;
  }

  /**
   * @return The maximum number of entries of an uploaded ZIP. Defaults to 10000, like the default
   *         of phive when it loads the ZIP. Values &le; 0 are ignored.
   */
  public static int getUploadZipMaxEntryCount ()
  {
    final int ret = getConfig ().getAsInt ("phorm.uploader.upload.zip.max-entry-count", DEFAULT_ZIP_MAX_ENTRY_COUNT);
    return ret > 0 ? ret : DEFAULT_ZIP_MAX_ENTRY_COUNT;
  }

  /** The default maximum size of a phorm response in bytes: 10 MB */
  public static final long DEFAULT_PHORM_MAX_RESPONSE_SIZE = 10L * CGlobal.BYTES_PER_MEGABYTE;

  /**
   * @return The base URL of the phorm instance, e.g. <code>http://localhost:8080</code>. May be
   *         <code>null</code> or empty if the connection to phorm is not configured.
   */
  @Nullable
  public static String getPhormBaseURL ()
  {
    return getConfig ().getAsString ("phorm.uploader.phorm.url");
  }

  /**
   * @return The value of the <code>X-Token</code> header for the validation APIs of phorm (secret).
   *         May be <code>null</code> if phorm requires no token for them.
   */
  @Nullable
  public static String getPhormToken ()
  {
    return getConfig ().getAsString ("phorm.uploader.phorm.token");
  }

  /**
   * @return The value of the <code>X-Token</code> header for the admin APIs of phorm (secret),
   *         matching <code>phorm.api.admin.token</code> on the phorm side. May be <code>null</code>
   *         if not configured - then the reload cannot be called.
   */
  @Nullable
  public static String getPhormAdminToken ()
  {
    return getConfig ().getAsString ("phorm.uploader.phorm.admin-token");
  }

  /**
   * @return The maximum size in bytes of a response of phorm that is read into memory. Defaults to
   *         10 MB (the default of the phorm client). Values &le; 0 are ignored.
   */
  public static long getPhormMaxResponseSize ()
  {
    final long ret = getConfig ().getAsLong ("phorm.uploader.phorm.max-response-size", DEFAULT_PHORM_MAX_RESPONSE_SIZE);
    return ret > 0 ? ret : DEFAULT_PHORM_MAX_RESPONSE_SIZE;
  }

  /**
   * @return The connect and response timeout in milliseconds for calls to phorm. Defaults to 10000.
   *         Values &le; 0 are ignored.
   */
  public static long getPhormTimeoutMillis ()
  {
    final long ret = getConfig ().getAsLong ("phorm.uploader.phorm.timeout-ms", 10_000L);
    return ret > 0 ? ret : 10_000L;
  }

  /**
   * @return The duration in milliseconds the list of VESIDs of phorm is cached. Defaults to 30000.
   *         A value &le; 0 disables the cache.
   */
  public static long getPhormCacheMillis ()
  {
    return getConfig ().getAsLong ("phorm.uploader.phorm.cache-ms", 30_000L);
  }

  /**
   * @return <code>true</code> to reload phorm automatically after every successful commit to a
   *         repository that phorm reads. Defaults to <code>false</code>.
   */
  public static boolean isPhormAutoReload ()
  {
    return getConfig ().getAsBoolean ("phorm.uploader.phorm.auto-reload", false);
  }

  /**
   * @return The IDs of the uploader repositories that phorm reads, from the comma separated
   *         configuration property <code>phorm.uploader.phorm.repositories</code>. A commit to one
   *         of them can trigger a reload of phorm. Never <code>null</code>, empty if none is
   *         configured.
   */
  @NonNull
  public static Set <String> getPhormBackedRepositoryIDs ()
  {
    final Set <String> ret = new LinkedHashSet <> ();
    final String sValue = getConfig ().getAsString ("phorm.uploader.phorm.repositories");
    if (sValue != null)
      for (final String sPart : sValue.split (","))
      {
        final String sID = sPart.trim ();
        if (!sID.isEmpty ())
          ret.add (sID);
      }
    return ret;
  }

  /** The default time limit of the readiness check */
  public static final Duration DEFAULT_READY_TIMEOUT = Duration.ofSeconds (2);

  /**
   * @return The maximum duration the readiness check (<code>/ready</code>) may take, before the
   *         application is considered to be not ready. Defaults to 2 seconds. Configured with
   *         <code>phorm.uploader.ready.timeout</code> using the duration syntax of ph-config (e.g.
   *         <code>2s</code>). A value of 0 or less runs the check without a time limit.
   */
  @NonNull
  public static Duration getReadyTimeout ()
  {
    final Duration ret = getConfig ().getAsConfigDuration ("phorm.uploader.ready.timeout");
    return ret != null ? ret : DEFAULT_READY_TIMEOUT;
  }

  /**
   * @return <code>true</code> if the application must refuse to start in production mode
   *         (<code>global.production=true</code>) as long as the predefined administrator still has
   *         the default password. Defaults to <code>true</code>.
   */
  public static boolean isRefuseDefaultAdminPasswordInProduction ()
  {
    return getConfig ().getAsBoolean ("phorm.uploader.admin.refuse-default-password-in-production", true);
  }

  /**
   * @return <code>true</code> if the header <code>Strict-Transport-Security</code> should be sent.
   *         Defaults to <code>false</code>, because the header is only valid over HTTPS and should
   *         only be sent if the application is reachable via HTTPS only (e.g. behind a TLS
   *         terminating proxy).
   */
  public static boolean isHstsEnabled ()
  {
    return getConfig ().getAsBoolean ("phorm.uploader.security.hsts.enabled", false);
  }

  /**
   * @return The <code>max-age</code> in seconds of the HSTS header. Defaults to one year.
   */
  public static long getHstsMaxAgeSeconds ()
  {
    final long ret = getConfig ().getAsLong ("phorm.uploader.security.hsts.max-age-seconds", 31_536_000L);
    return ret >= 0 ? ret : 31_536_000L;
  }
}
