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

import java.time.OffsetDateTime;
import java.util.HashMap;
import java.util.Map;

import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

import com.helger.base.enforce.ValueEnforcer;
import com.helger.base.state.ESuccess;
import com.helger.diver.repo.ERepoHashState;
import com.helger.diver.repo.IRepoStorageContent;
import com.helger.diver.repo.IRepoStorageReadItem;
import com.helger.diver.repo.IRepoStorageType;
import com.helger.diver.repo.RepoStorageContentByteArray;
import com.helger.diver.repo.RepoStorageKey;
import com.helger.diver.repo.RepoStorageReadItem;
import com.helger.diver.repo.toc.IRepoStorageWithToc;

/**
 * A read-only view on a repository storage, that additionally contains artefacts that are not yet
 * written. It is used to check a VES before its resources were uploaded: the checks of the VES (the
 * same as ph-scuba runs on upload) read the resources from the repository, but the guided wizards
 * upload the resources first and the VES last. Nothing is ever written to or deleted from the
 * underlying storage through this class.
 *
 * @author Philip Helger
 */
final class PendingArtefactsOverlayStorage implements IRepoStorageWithToc
{
  private final IRepoStorageWithToc m_aDelegate;
  private final Map <String, byte []> m_aPendingContent = new HashMap <> ();
  private final Map <String, byte []> m_aPendingSha256 = new HashMap <> ();

  /**
   * Constructor
   *
   * @param aDelegate
   *        The storage that is read for everything that is not pending. May not be
   *        <code>null</code>.
   */
  PendingArtefactsOverlayStorage (@NonNull final IRepoStorageWithToc aDelegate)
  {
    ValueEnforcer.notNull (aDelegate, "Delegate");
    m_aDelegate = aDelegate;
  }

  /**
   * Add an artefact that takes precedence over the same key in the underlying storage.
   *
   * @param aKey
   *        The key. May not be <code>null</code>.
   * @param aContent
   *        The content. May not be <code>null</code>.
   * @param aSha256
   *        The SHA-256 digest of the content. May not be <code>null</code>.
   * @return this for chaining
   */
  @NonNull
  PendingArtefactsOverlayStorage addPending (@NonNull final RepoStorageKey aKey,
                                             @NonNull final byte [] aContent,
                                             @NonNull final byte [] aSha256)
  {
    ValueEnforcer.notNull (aKey, "Key");
    ValueEnforcer.notNull (aContent, "Content");
    ValueEnforcer.notNull (aSha256, "Sha256");
    m_aPendingContent.put (aKey.getPath (), aContent.clone ());
    m_aPendingSha256.put (aKey.getPath (), aSha256.clone ());
    return this;
  }

  @NonNull
  public String getID ()
  {
    return m_aDelegate.getID ();
  }

  public boolean exists (@NonNull final RepoStorageKey aKey)
  {
    return m_aPendingContent.containsKey (aKey.getPath ()) || m_aDelegate.exists (aKey);
  }

  @Nullable
  public IRepoStorageReadItem read (@NonNull final RepoStorageKey aKey)
  {
    final byte [] aContent = m_aPendingContent.get (aKey.getPath ());
    if (aContent == null)
      return m_aDelegate.read (aKey);
    final byte [] aSha256 = m_aPendingSha256.get (aKey.getPath ());
    return new RepoStorageReadItem (RepoStorageContentByteArray.of (aContent),
                                    aSha256,
                                    aSha256,
                                    ERepoHashState.VERIFIED_MATCHING);
  }

  @Nullable
  public byte [] readHashValue (@NonNull final RepoStorageKey aKey)
  {
    final byte [] aSha256 = m_aPendingSha256.get (aKey.getPath ());
    if (aSha256 == null)
      return m_aDelegate.readHashValue (aKey);
    return aSha256.clone ();
  }

  @NonNull
  public IRepoStorageType getRepoType ()
  {
    return m_aDelegate.getRepoType ();
  }

  public boolean canWrite ()
  {
    return false;
  }

  @NonNull
  public ESuccess write (@NonNull final RepoStorageKey aKey,
                         @NonNull final IRepoStorageContent aContent,
                         @Nullable final OffsetDateTime aLastModified)
  {
    // This view is never written
    return ESuccess.FAILURE;
  }

  public boolean canDelete ()
  {
    return false;
  }

  @NonNull
  public ESuccess delete (@NonNull final RepoStorageKey aKey)
  {
    return ESuccess.FAILURE;
  }

  public boolean isEnableTocUpdates ()
  {
    return false;
  }
}
