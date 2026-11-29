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
import org.jspecify.annotations.Nullable;

import com.helger.annotation.concurrent.Immutable;
import com.helger.annotation.style.ReturnsMutableCopy;
import com.helger.base.enforce.ValueEnforcer;
import com.helger.collection.commons.CommonsArrayList;
import com.helger.collection.commons.ICommonsList;
import com.helger.phorm.uploader.config.CApp;
import com.helger.phorm.uploader.text.LocalizedMessage;

/**
 * The result of the check of a publishing wizard (the dry run): what would be written, the
 * generated VES, and all findings. Nothing was written when this object was created.
 *
 * @author Philip Helger
 */
@Immutable
public final class WizardPlan
{
  private final ICommonsList <LocalizedMessage> m_aErrors;
  private final ICommonsList <LocalizedMessage> m_aWarnings;
  private final ICommonsList <LocalizedMessage> m_aInfos;
  private final ICommonsList <WizardPlanItem> m_aItems;
  private final String m_sVesXml;
  private final byte [] m_aResourceBytes;
  private final String m_sMain;
  private final ICommonsList <String> m_aMainCandidates;
  private final VersionSuggestion m_aVersionSuggestion;

  WizardPlan (@NonNull final ICommonsList <LocalizedMessage> aErrors,
                 @NonNull final ICommonsList <LocalizedMessage> aWarnings,
                 @NonNull final ICommonsList <LocalizedMessage> aInfos,
                 @NonNull final ICommonsList <WizardPlanItem> aItems,
                 @Nullable final String sVesXml,
                 final byte @Nullable [] aResourceBytes,
                 @Nullable final String sMain,
                 @NonNull final ICommonsList <String> aMainCandidates,
                 @Nullable final VersionSuggestion aVersionSuggestion)
  {
    ValueEnforcer.notNull (aErrors, "Errors");
    ValueEnforcer.notNull (aWarnings, "Warnings");
    ValueEnforcer.notNull (aInfos, "Infos");
    ValueEnforcer.notNull (aItems, "Items");
    ValueEnforcer.notNull (aMainCandidates, "MainCandidates");
    m_aErrors = new CommonsArrayList <> (aErrors);
    m_aWarnings = new CommonsArrayList <> (aWarnings);
    m_aInfos = new CommonsArrayList <> (aInfos);
    m_aItems = new CommonsArrayList <> (aItems);
    m_sVesXml = sVesXml;
    m_aResourceBytes = aResourceBytes;
    m_sMain = sMain;
    m_aMainCandidates = new CommonsArrayList <> (aMainCandidates);
    m_aVersionSuggestion = aVersionSuggestion;
  }

  /**
   * @return <code>true</code> if the commit is possible: no errors and no artefact in conflict.
   */
  public boolean isOK ()
  {
    return m_aErrors.isEmpty () && m_aItems.containsOnly (x -> x.getState ().isAcceptable ());
  }

  /**
   * @return <code>true</code> if an existing SNAPSHOT artefact would be overwritten. This needs a
   *         confirmation of the user.
   */
  public boolean isOverwriteConfirmationNeeded ()
  {
    return m_aItems.containsAny (x -> x.getState () == EWizardItemState.OVERWRITE);
  }

  /**
   * @return <code>true</code> if there is nothing to write, because everything is already
   *         present with identical content.
   */
  public boolean isNothingToDo ()
  {
    return m_aItems.isNotEmpty () && m_aItems.containsOnly (x -> x.getState () == EWizardItemState.IDENTICAL);
  }

  @NonNull
  private static ICommonsList <String> _getAll (@NonNull final ICommonsList <LocalizedMessage> aMessages,
                                                @NonNull final Locale aDisplayLocale)
  {
    final ICommonsList <String> ret = new CommonsArrayList <> ();
    for (final LocalizedMessage aMessage : aMessages)
      ret.add (aMessage.getText (aDisplayLocale));
    return ret;
  }

  /**
   * @return The errors in English, as used in the log. Never <code>null</code>.
   */
  @NonNull
  @ReturnsMutableCopy
  public ICommonsList <String> getAllErrors ()
  {
    return _getAll (m_aErrors, CApp.DEFAULT_LOCALE);
  }

  /**
   * @param aDisplayLocale
   *        The locale to resolve the texts in. May not be <code>null</code>.
   * @return The errors in the locale. Never <code>null</code>.
   */
  @NonNull
  @ReturnsMutableCopy
  public ICommonsList <String> getAllErrors (@NonNull final Locale aDisplayLocale)
  {
    return _getAll (m_aErrors, aDisplayLocale);
  }

  /**
   * @return The warnings in English, as used in the log. Never <code>null</code>.
   */
  @NonNull
  @ReturnsMutableCopy
  public ICommonsList <String> getAllWarnings ()
  {
    return _getAll (m_aWarnings, CApp.DEFAULT_LOCALE);
  }

  /**
   * @param aDisplayLocale
   *        The locale to resolve the texts in. May not be <code>null</code>.
   * @return The warnings in the locale. Never <code>null</code>.
   */
  @NonNull
  @ReturnsMutableCopy
  public ICommonsList <String> getAllWarnings (@NonNull final Locale aDisplayLocale)
  {
    return _getAll (m_aWarnings, aDisplayLocale);
  }

  /**
   * @return The infos in English, as used in the log. Never <code>null</code>.
   */
  @NonNull
  @ReturnsMutableCopy
  public ICommonsList <String> getAllInfos ()
  {
    return _getAll (m_aInfos, CApp.DEFAULT_LOCALE);
  }

  /**
   * @param aDisplayLocale
   *        The locale to resolve the texts in. May not be <code>null</code>.
   * @return The infos in the locale. Never <code>null</code>.
   */
  @NonNull
  @ReturnsMutableCopy
  public ICommonsList <String> getAllInfos (@NonNull final Locale aDisplayLocale)
  {
    return _getAll (m_aInfos, aDisplayLocale);
  }

  /**
   * @return The artefacts in the order they are written: the resource first, the VES last. Empty
   *         if the check failed before the artefacts were known.
   */
  @NonNull
  @ReturnsMutableCopy
  public ICommonsList <WizardPlanItem> getAllItems ()
  {
    return m_aItems.getClone ();
  }

  /**
   * @return The generated VES as XML text. <code>null</code> if it could not be generated.
   */
  @Nullable
  public String getVesXml ()
  {
    return m_sVesXml;
  }

  /**
   * @return The bytes of the resource that are written before the VES. For a wizard that converts
   *         the input this is not the uploaded file. <code>null</code> if the check failed.
   */
  byte @Nullable [] getResourceBytes ()
  {
    return m_aResourceBytes;
  }

  /**
   * @return The path of the main file (XML Schema or Schematron) inside the ZIP that is used. <code>null</code> for a
   *         single file or if it is not known.
   */
  @Nullable
  public String getMain ()
  {
    return m_sMain;
  }

  /**
   * @return The paths of all candidates for the main file inside the uploaded ZIP (XML Schemas or Schematrons), to select the main one from.
   *         Empty for a single file.
   */
  @NonNull
  @ReturnsMutableCopy
  public ICommonsList <String> getAllMainCandidates ()
  {
    return m_aMainCandidates.getClone ();
  }

  /**
   * @return The suggestion for the version of the VES. <code>null</code> if the repository or the
   *         artifact is not known.
   */
  @Nullable
  public VersionSuggestion getVersionSuggestion ()
  {
    return m_aVersionSuggestion;
  }
}
