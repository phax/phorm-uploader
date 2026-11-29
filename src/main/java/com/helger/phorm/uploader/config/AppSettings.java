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
}
