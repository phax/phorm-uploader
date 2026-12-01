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

import java.util.Locale;

import org.jspecify.annotations.NonNull;

import com.helger.annotation.Nonempty;
import com.helger.phorm.uploader.config.CApp;
import com.helger.phorm.uploader.text.ECommonText;
import com.helger.phorm.uploader.text.ERepositoryText;
import com.helger.text.display.IHasDisplayTextWithArgs;

/**
 * The result of checking whether a repository can be read or written.
 *
 * @author Philip Helger
 */
public enum ERepositoryAccess
{
  /** The access is possible */
  YES (ECommonText.YES),
  /** The access is not possible */
  NO (ECommonText.NO),
  /** The access is configured but cannot be verified without accessing the network */
  UNKNOWN (ERepositoryText.ACCESS_UNKNOWN);

  private final IHasDisplayTextWithArgs m_aText;

  ERepositoryAccess (@NonNull final IHasDisplayTextWithArgs aText)
  {
    m_aText = aText;
  }

  /**
   * @return The English display text.
   */
  @NonNull
  @Nonempty
  public String getDisplayText ()
  {
    return getDisplayText (CApp.DEFAULT_LOCALE);
  }

  /**
   * @param aDisplayLocale
   *        The locale to resolve the text in. May not be <code>null</code>.
   * @return The display text in the locale. Never <code>null</code>.
   */
  @NonNull
  @Nonempty
  public String getDisplayText (@NonNull final Locale aDisplayLocale)
  {
    return m_aText.getDisplayText (aDisplayLocale);
  }
}
