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
package com.helger.phorm.uploader.repo;

import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

import org.jspecify.annotations.NonNull;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.helger.annotation.concurrent.Immutable;
import com.helger.base.enforce.ValueEnforcer;
import com.helger.diver.repo.RepoStorageKey;
import com.helger.diver.repo.config.ConfiguredRepoStorage;
import com.helger.diver.repo.toc.RepoTopTocServiceRepoBasedXML;
import com.helger.phorm.uploader.text.ERepositoryText;
import com.helger.phorm.uploader.text.LocalizedMessage;

/**
 * Actively probes a repository, so that "not verified" can be replaced by a result. The ph-diver
 * storages report every failure (not reachable, access denied, missing) as "does not exist", so the
 * only meaningful probe is to look for a file that must exist: the top-level table of contents
 * <code>toptoc-diver.xml</code>. A repository without such a file cannot be probed. Only one read
 * request (an existence check) is made, with a time limit. Nothing is ever written.
 *
 * @author Philip Helger
 */
@Immutable
public final class RepositoryProber
{
  private static final Logger LOGGER = LoggerFactory.getLogger (RepositoryProber.class);

  private RepositoryProber ()
  {}

  /**
   * Probe the provided repository.
   *
   * @param aEntry
   *        The repository. May not be <code>null</code>.
   * @param nTimeoutMillis
   *        The maximum duration of the probe in milliseconds. Must be &gt; 0.
   * @return Never <code>null</code>.
   */
  @NonNull
  public static RepositoryProbeResult probe (@NonNull final RepositoryEntry aEntry, final long nTimeoutMillis)
  {
    ValueEnforcer.notNull (aEntry, "Entry");
    ValueEnforcer.isGT0 (nTimeoutMillis, "TimeoutMillis");

    final ConfiguredRepoStorage aStorage = aEntry.getStorage ();
    if (aStorage == null)
      return new RepositoryProbeResult (ERepositoryAccess.NO, LocalizedMessage.of (ERepositoryText.PROBE_NOT_OPEN));
    if (!aStorage.hasTopTocService ())
      return new RepositoryProbeResult (ERepositoryAccess.UNKNOWN, LocalizedMessage.of (ERepositoryText.PROBE_NO_TOC));

    final RepoStorageKey aKey = new RepoStorageKey (RepoTopTocServiceRepoBasedXML.FILENAME_TOP_TOC_DIVER_XML);
    final ExecutorService aExecutor = Executors.newSingleThreadExecutor (r -> {
      final Thread ret = new Thread (r, "repository-probe");
      ret.setDaemon (true);
      return ret;
    });
    try
    {
      final Future <Boolean> aFuture = aExecutor.submit (() -> Boolean.valueOf (aStorage.getRepoStorage ()
                                                                                        .exists (aKey)));
      try
      {
        if (aFuture.get (nTimeoutMillis, TimeUnit.MILLISECONDS).booleanValue ())
          return new RepositoryProbeResult (ERepositoryAccess.YES, LocalizedMessage.of (ERepositoryText.PROBE_OK));
        return new RepositoryProbeResult (ERepositoryAccess.NO,
                                          LocalizedMessage.of (ERepositoryText.PROBE_UNREACHABLE));
      }
      catch (final TimeoutException ex)
      {
        aFuture.cancel (true);
        return new RepositoryProbeResult (ERepositoryAccess.NO,
                                          LocalizedMessage.of (ERepositoryText.PROBE_TIMEOUT,
                                                               Long.toString (nTimeoutMillis)));
      }
      catch (final InterruptedException ex)
      {
        Thread.currentThread ().interrupt ();
        return new RepositoryProbeResult (ERepositoryAccess.UNKNOWN,
                                          LocalizedMessage.of (ERepositoryText.PROBE_INTERRUPTED));
      }
      catch (final ExecutionException ex)
      {
        // Only the class name - the message may contain locations
        LOGGER.warn ("Failed to probe repository '" +
                     aEntry.getID () +
                     "': " +
                     (ex.getCause () == null ? ex : ex.getCause ()).getClass ().getSimpleName ());
        return new RepositoryProbeResult (ERepositoryAccess.NO, LocalizedMessage.of (ERepositoryText.PROBE_FAILED));
      }
    }
    finally
    {
      aExecutor.shutdownNow ();
    }
  }
}
