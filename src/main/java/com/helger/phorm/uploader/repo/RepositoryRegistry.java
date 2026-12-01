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

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.locks.ReentrantLock;
import java.util.concurrent.locks.ReentrantReadWriteLock;
import java.util.function.Supplier;

import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.helger.annotation.concurrent.GuardedBy;
import com.helger.annotation.concurrent.ThreadSafe;
import com.helger.annotation.style.UsedViaReflection;
import com.helger.annotation.style.VisibleForTesting;
import com.helger.phorm.uploader.config.AppSettings;
import com.helger.phorm.uploader.text.ERepositoryText;
import com.helger.phorm.uploader.text.LocalizedMessage;
import com.helger.scope.IScope;
import com.helger.scope.singleton.AbstractGlobalSingleton;

/**
 * The registry of all repositories of the configured ph-diver repository configuration file. The
 * configuration is read when the application starts and again on {@link #reload()}.<br>
 * Locking: an action that uses a repository storage runs via
 * {@link #withReadAccess(String, IRepositoryAction)} or
 * {@link #withWriteAccess(String, long, IRepositoryAction)}. Both hold a shared lock that
 * {@link #reload()} needs exclusively before it closes the old storages, so a reload waits for all
 * running actions and never closes a storage in use. Writes are serialised per repository.
 *
 * @author Philip Helger
 */
@ThreadSafe
public final class RepositoryRegistry extends AbstractGlobalSingleton
{
  private static final Logger LOGGER = LoggerFactory.getLogger (RepositoryRegistry.class);

  private final Supplier <RepositoryLoadResult> m_aLoader;
  /** Shared by all actions on a storage, exclusive for closing storages */
  private final ReentrantReadWriteLock m_aLifecycleLock = new ReentrantReadWriteLock (true);
  /** One write lock per repository ID; they survive a reload */
  private final Map <String, ReentrantLock> m_aWriteLocks = new ConcurrentHashMap <> ();
  @GuardedBy ("m_aRWLock")
  private RepositoryLoadResult m_aResult;
  @GuardedBy ("m_aRWLock")
  private final Map <String, RepositoryProbeResult> m_aProbeResults = new HashMap <> ();

  /**
   * @deprecated Only called via reflection
   */
  @Deprecated (forRemoval = false)
  @UsedViaReflection
  public RepositoryRegistry ()
  {
    m_aLoader = () -> RepositoryLoader.load (AppSettings.getRepositoryConfigFile (), AppSettings.getConfig ());
  }

  /**
   * Constructor for tests, that is independent of the global scope and of the configuration.
   *
   * @param aInitial
   *        The initial state. May not be <code>null</code>.
   * @param aLoader
   *        The loader used by {@link #reload()}. May not be <code>null</code>.
   */
  @VisibleForTesting
  RepositoryRegistry (@NonNull final RepositoryLoadResult aInitial,
                      @NonNull final Supplier <RepositoryLoadResult> aLoader)
  {
    m_aLoader = aLoader;
    m_aResult = aInitial;
  }

  @NonNull
  public static RepositoryRegistry getInstance ()
  {
    return getGlobalSingleton (RepositoryRegistry.class);
  }

  @Override
  protected void onAfterInstantiation (@NonNull final IScope aScope)
  {
    final RepositoryLoadResult aResult = m_aLoader.get ();
    m_aRWLock.writeLocked (() -> m_aResult = aResult);
  }

  @Override
  protected void onBeforeDestroy (@NonNull final IScope aScopeToBeDestroyed) throws Exception
  {
    // Wait for all running actions
    m_aLifecycleLock.writeLock ().lock ();
    try
    {
      final RepositoryLoadResult aResult = m_aRWLock.writeLockedGet (() -> {
        final RepositoryLoadResult ret = m_aResult;
        m_aResult = null;
        return ret;
      });
      if (aResult != null)
        aResult.close ();
    }
    finally
    {
      m_aLifecycleLock.writeLock ().unlock ();
    }
  }

  /**
   * @return The current state of all repositories. Never <code>null</code>. The result is a
   *         snapshot: it is replaced as a whole by {@link #reload()}.
   */
  @NonNull
  public RepositoryLoadResult getLoadResult ()
  {
    return m_aRWLock.readLockedGet (() -> m_aResult);
  }

  /**
   * Read the repository configuration file again and open all repositories. The previously opened
   * storages are closed afterwards, but only after all running actions (see
   * {@link #withReadAccess(String, IRepositoryAction)} and
   * {@link #withWriteAccess(String, long, IRepositoryAction)}) are finished. Don't keep a storage
   * across requests.
   *
   * @return The new state. Never <code>null</code>.
   */
  @NonNull
  public synchronized RepositoryLoadResult reload ()
  {
    LOGGER.info ("Reloading the repository configuration");
    // Opening takes time and needs no lock
    final RepositoryLoadResult aNewResult = m_aLoader.get ();
    // Wait for all running actions
    m_aLifecycleLock.writeLock ().lock ();
    try
    {
      final RepositoryLoadResult aOldResult = m_aRWLock.writeLockedGet (() -> {
        final RepositoryLoadResult ret = m_aResult;
        m_aResult = aNewResult;
        // Probe results belong to the old storages
        m_aProbeResults.clear ();
        return ret;
      });
      if (aOldResult != null)
        aOldResult.close ();
    }
    finally
    {
      m_aLifecycleLock.writeLock ().unlock ();
    }
    return aNewResult;
  }

  @NonNull
  private RepositoryEntry _getOpenEntry (@Nullable final String sID) throws RepositoryAccessException
  {
    final RepositoryEntry aEntry = getLoadResult ().getEntryOfID (sID);
    if (aEntry == null)
      throw new RepositoryAccessException (RepositoryAccessException.EReason.UNKNOWN_REPOSITORY,
                                           LocalizedMessage.of (ERepositoryText.ERR_NO_SUCH_REPOSITORY, sID));
    if (!aEntry.isOpen ())
      throw new RepositoryAccessException (RepositoryAccessException.EReason.NOT_OPEN,
                                           LocalizedMessage.of (ERepositoryText.ERR_REPOSITORY_NOT_OPEN, sID));
    return aEntry;
  }

  /**
   * Run an action on a repository, that is guaranteed to see an open storage: a reload waits until
   * the action is finished. Other actions can run in parallel.
   *
   * @param <T>
   *        The result type
   * @param sID
   *        The repository ID. May be <code>null</code>.
   * @param aAction
   *        The action. May not be <code>null</code>.
   * @return The result of the action
   * @throws RepositoryAccessException
   *         If the repository does not exist or is not open
   */
  public <T> T withReadAccess (@Nullable final String sID, @NonNull final IRepositoryAction <T> aAction)
                                                                                                         throws RepositoryAccessException
  {
    m_aLifecycleLock.readLock ().lock ();
    try
    {
      return aAction.execute (_getOpenEntry (sID));
    }
    finally
    {
      m_aLifecycleLock.readLock ().unlock ();
    }
  }

  /**
   * Run an action on a repository with the exclusive write lock of that repository: all writes to
   * one repository are serialised and a reload waits until the action is finished.
   *
   * @param <T>
   *        The result type
   * @param sID
   *        The repository ID. May be <code>null</code>.
   * @param nTimeoutMillis
   *        The maximum duration in milliseconds to wait for the write lock.
   * @param aAction
   *        The action. May not be <code>null</code>.
   * @return The result of the action
   * @throws RepositoryAccessException
   *         If the repository does not exist, is not open or the write lock was not available in
   *         time
   */
  public <T> T withWriteAccess (@Nullable final String sID,
                                final long nTimeoutMillis,
                                @NonNull final IRepositoryAction <T> aAction) throws RepositoryAccessException
  {
    m_aLifecycleLock.readLock ().lock ();
    try
    {
      final RepositoryEntry aEntry = _getOpenEntry (sID);
      final ReentrantLock aWriteLock = m_aWriteLocks.computeIfAbsent (sID, k -> new ReentrantLock (true));
      boolean bLocked = false;
      try
      {
        bLocked = aWriteLock.tryLock (nTimeoutMillis, TimeUnit.MILLISECONDS);
      }
      catch (final InterruptedException ex)
      {
        Thread.currentThread ().interrupt ();
      }
      if (!bLocked)
        throw new RepositoryAccessException (RepositoryAccessException.EReason.BUSY,
                                             LocalizedMessage.of (ERepositoryText.ERR_REPOSITORY_BUSY, sID));
      try
      {
        return aAction.execute (aEntry);
      }
      finally
      {
        aWriteLock.unlock ();
      }
    }
    finally
    {
      m_aLifecycleLock.readLock ().unlock ();
    }
  }

  /**
   * @param sID
   *        The repository ID. May be <code>null</code>.
   * @return The result of the last probe of the repository since the last (re)load or
   *         <code>null</code> if it was not probed.
   */
  @Nullable
  public RepositoryProbeResult getProbeResult (@Nullable final String sID)
  {
    return m_aRWLock.readLockedGet (() -> m_aProbeResults.get (sID));
  }

  /**
   * Actively probe the repository with the provided ID, see {@link RepositoryProber}. The result is
   * kept until the next reload.
   *
   * @param sID
   *        The repository ID. May be <code>null</code>.
   * @return <code>null</code> if there is no such repository.
   */
  @Nullable
  public RepositoryProbeResult probe (@Nullable final String sID)
  {
    final RepositoryLoadResult aLoadResult = getLoadResult ();
    final RepositoryEntry aEntry = aLoadResult.getEntryOfID (sID);
    if (aEntry == null)
      return null;
    final RepositoryProbeResult ret;
    // A reload must not close the storage while it is probed
    m_aLifecycleLock.readLock ().lock ();
    try
    {
      ret = RepositoryProber.probe (aEntry, AppSettings.getRepositoryProbeTimeoutMillis ());
    }
    finally
    {
      m_aLifecycleLock.readLock ().unlock ();
    }
    m_aRWLock.writeLocked (() -> {
      // Ignore the result if the configuration was reloaded in the meantime
      if (m_aResult == aLoadResult)
        m_aProbeResults.put (sID, ret);
    });
    return ret;
  }
}
