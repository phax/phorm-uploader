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

import org.jspecify.annotations.NonNull;

import com.helger.base.enforce.ValueEnforcer;

/**
 * The exception if a repository cannot be accessed for an action.
 *
 * @author Philip Helger
 */
public class RepositoryAccessException extends Exception
{
  /**
   * The reason why the access is not possible
   */
  public enum EReason
  {
    /** There is no repository with the provided ID */
    UNKNOWN_REPOSITORY,
    /** The repository could not be opened */
    NOT_OPEN,
    /** The write lock of the repository was not available in time */
    BUSY
  }

  private final EReason m_eReason;

  public RepositoryAccessException (@NonNull final EReason eReason, @NonNull final String sMessage)
  {
    super (sMessage);
    ValueEnforcer.notNull (eReason, "Reason");
    m_eReason = eReason;
  }

  @NonNull
  public final EReason getReason ()
  {
    return m_eReason;
  }
}
