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

import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.helger.annotation.concurrent.GuardedBy;
import com.helger.annotation.concurrent.ThreadSafe;
import com.helger.annotation.style.UsedViaReflection;
import com.helger.base.concurrent.SimpleReadWriteLock;
import com.helger.phorm.uploader.config.AppSettings;
import com.helger.scope.IScope;
import com.helger.scope.singleton.AbstractGlobalSingleton;

/**
 * The registry of all repositories of the configured ph-diver repository configuration file. The
 * configuration is read when the application starts and again on {@link #reload()}.
 *
 * @author Philip Helger
 */
@ThreadSafe
public final class RepositoryRegistry extends AbstractGlobalSingleton
{
  private static final Logger LOGGER = LoggerFactory.getLogger (RepositoryRegistry.class);

  private final SimpleReadWriteLock m_aRWLock = new SimpleReadWriteLock ();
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
  {}

  @NonNull
  public static RepositoryRegistry getInstance ()
  {
    return getGlobalSingleton (RepositoryRegistry.class);
  }

  @Override
  protected void onAfterInstantiation (@NonNull final IScope aScope)
  {
    final RepositoryLoadResult aResult = RepositoryLoader.load (AppSettings.getRepositoryConfigFile (),
                                                                AppSettings.getConfig ());
    m_aRWLock.writeLocked ( () -> m_aResult = aResult);
  }

  @Override
  protected void onBeforeDestroy (@NonNull final IScope aScopeToBeDestroyed) throws Exception
  {
    final RepositoryLoadResult aResult = m_aRWLock.writeLockedGet ( () -> {
      final RepositoryLoadResult ret = m_aResult;
      m_aResult = null;
      return ret;
    });
    if (aResult != null)
      aResult.close ();
  }

  /**
   * @return The current state of all repositories. Never <code>null</code>. The result is a
   *         snapshot: it is replaced as a whole by {@link #reload()}.
   */
  @NonNull
  public RepositoryLoadResult getLoadResult ()
  {
    return m_aRWLock.readLockedGet ( () -> m_aResult);
  }

  /**
   * Read the repository configuration file again and open all repositories. The previously opened
   * storages are closed afterwards, so don't keep a storage across requests.
   *
   * @return The new state. Never <code>null</code>.
   */
  @NonNull
  public synchronized RepositoryLoadResult reload ()
  {
    LOGGER.info ("Reloading the repository configuration");
    final RepositoryLoadResult aNewResult = RepositoryLoader.load (AppSettings.getRepositoryConfigFile (),
                                                                   AppSettings.getConfig ());
    final RepositoryLoadResult aOldResult = m_aRWLock.writeLockedGet ( () -> {
      final RepositoryLoadResult ret = m_aResult;
      m_aResult = aNewResult;
      // Probe results belong to the old storages
      m_aProbeResults.clear ();
      return ret;
    });
    if (aOldResult != null)
      aOldResult.close ();
    return aNewResult;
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
    return m_aRWLock.readLockedGet ( () -> m_aProbeResults.get (sID));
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
    final RepositoryProbeResult ret = RepositoryProber.probe (aEntry, AppSettings.getRepositoryProbeTimeoutMillis ());
    m_aRWLock.writeLocked ( () -> {
      // Ignore the result if the configuration was reloaded in the meantime
      if (m_aResult == aLoadResult)
        m_aProbeResults.put (sID, ret);
    });
    return ret;
  }
}
