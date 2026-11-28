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

import com.helger.annotation.Nonempty;

/**
 * The result of checking whether a repository can be read or written.
 *
 * @author Philip Helger
 */
public enum ERepositoryAccess
{
  /** The access is possible */
  YES ("Yes"),
  /** The access is not possible */
  NO ("No"),
  /** The access is configured but cannot be verified without accessing the network */
  UNKNOWN ("Not verified");

  private final String m_sDisplayText;

  ERepositoryAccess (@NonNull @Nonempty final String sDisplayText)
  {
    m_sDisplayText = sDisplayText;
  }

  @NonNull
  @Nonempty
  public String getDisplayText ()
  {
    return m_sDisplayText;
  }
}
