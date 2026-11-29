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

import java.time.Duration;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

import org.jspecify.annotations.NonNull;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.helger.annotation.concurrent.ThreadSafe;
import com.helger.annotation.style.VisibleForTesting;
import com.helger.base.concurrent.BasicThreadFactory;
import com.helger.phorm.uploader.config.AppSettings;
import com.helger.phorm.uploader.repo.RepositoryEntry;
import com.helger.phorm.uploader.repo.RepositoryLoadResult;
import com.helger.phorm.uploader.repo.RepositoryRegistry;
import com.helger.photon.audit.AuditHelper;
import com.helger.photon.security.mgr.PhotonSecurityManager;

/**
 * Evaluates the readiness of the application. The application is ready if
 * <ul>
 * <li>the repository configuration was read and at least one repository is open, and</li>
 * <li>the user data and the audit data of ph-oton are usable.</li>
 * </ul>
 * The reachability of phorm and the writability of single repositories are deliberately not part
 * of it: the uploader works without phorm, and these states are shown on the status pages. The
 * checks are cheap (no network access, no repository access) and run in a separate thread with a
 * time limit, so that a readiness request never blocks an HTTP thread indefinitely.
 *
 * @author Philip Helger
 */
@ThreadSafe
public final class AppReadiness
{
  private static final Logger LOGGER = LoggerFactory.getLogger (AppReadiness.class);

  /**
   * A cached thread pool, so that a check that is still stuck does not delay the next readiness
   * request.
   */
  private static final ExecutorService EXECUTOR = Executors.newCachedThreadPool (BasicThreadFactory.builder ()
                                                                                                   .namingPattern ("phorm-uploader-ready-%d")
                                                                                                   .daemon (true)
                                                                                                   .build ());

  private AppReadiness ()
  {}

  /**
   * Run the checks in the calling thread.
   *
   * @return <code>true</code> if all checks succeed. Never throws.
   */
  @VisibleForTesting
  static boolean areAllChecksSuccessful ()
  {
    try
    {
      // Repositories
      final RepositoryLoadResult aLoadResult = RepositoryRegistry.getInstance ().getLoadResult ();
      if (!aLoadResult.isConfigured () || aLoadResult.getAllEntries ().getCount (RepositoryEntry::isOpen) == 0)
        return false;

      // ph-oton user data
      if (PhotonSecurityManager.getUserMgr ().getActiveUserCount () <= 0)
        return false;

      // ph-oton audit data
      if (AuditHelper.getAuditor () == null || PhotonSecurityManager.getAuditMgr ().getLastAuditItems (1) == null)
        return false;

      return true;
    }
    catch (final RuntimeException ex)
    {
      // E.g. the global scope is not yet available or already gone
      LOGGER.warn ("The readiness check failed with an exception: " + ex.getMessage ());
      return false;
    }
  }

  /**
   * Run the provided check, but never take longer than the provided timeout.
   *
   * @param aCheck
   *        The check to run. May not be <code>null</code>.
   * @param aTimeout
   *        The maximum duration. If it is <code>null</code> or &le; 0, the check is invoked in the
   *        calling thread without a time limit.
   * @return <code>true</code> only if the check reported <code>true</code> in time.
   */
  @VisibleForTesting
  static boolean runWithTimeout (@NonNull final Callable <Boolean> aCheck, final Duration aTimeout)
  {
    if (aTimeout == null || aTimeout.isZero () || aTimeout.isNegative ())
    {
      try
      {
        return aCheck.call ().booleanValue ();
      }
      catch (final Exception ex)
      {
        LOGGER.warn ("The readiness check failed with an exception: " + ex.getMessage ());
        return false;
      }
    }

    final Future <Boolean> aFuture = EXECUTOR.submit (aCheck);
    try
    {
      return aFuture.get (aTimeout.toMillis (), TimeUnit.MILLISECONDS).booleanValue ();
    }
    catch (final TimeoutException ex)
    {
      aFuture.cancel (true);
      LOGGER.warn ("The readiness check did not finish within " +
                   aTimeout +
                   " - the application is considered to be not ready");
      return false;
    }
    catch (final InterruptedException ex)
    {
      Thread.currentThread ().interrupt ();
      return false;
    }
    catch (final ExecutionException ex)
    {
      LOGGER.warn ("The readiness check failed with an exception: " + ex.getCause ());
      return false;
    }
  }

  /**
   * @return <code>true</code> if the application is ready within the configured time limit.
   * @see AppSettings#getReadyTimeout()
   */
  public static boolean isReady ()
  {
    return runWithTimeout ( () -> Boolean.valueOf (areAllChecksSuccessful ()), AppSettings.getReadyTimeout ());
  }
}
