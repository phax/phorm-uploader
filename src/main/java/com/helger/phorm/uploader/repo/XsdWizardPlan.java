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
import org.jspecify.annotations.Nullable;

import com.helger.annotation.concurrent.Immutable;
import com.helger.annotation.style.ReturnsMutableCopy;
import com.helger.base.enforce.ValueEnforcer;
import com.helger.collection.commons.CommonsArrayList;
import com.helger.collection.commons.ICommonsList;

/**
 * The result of the check of the wizard "Publish XSD" (the dry run): what would be written, the
 * generated VES, and all findings. Nothing was written when this object was created.
 *
 * @author Philip Helger
 */
@Immutable
public final class XsdWizardPlan
{
  private final ICommonsList <String> m_aErrors;
  private final ICommonsList <String> m_aWarnings;
  private final ICommonsList <String> m_aInfos;
  private final ICommonsList <XsdWizardPlanItem> m_aItems;
  private final String m_sVesXml;
  private final String m_sMain;
  private final ICommonsList <String> m_aXsdEntries;
  private final VersionSuggestion m_aVersionSuggestion;

  XsdWizardPlan (@NonNull final ICommonsList <String> aErrors,
                 @NonNull final ICommonsList <String> aWarnings,
                 @NonNull final ICommonsList <String> aInfos,
                 @NonNull final ICommonsList <XsdWizardPlanItem> aItems,
                 @Nullable final String sVesXml,
                 @Nullable final String sMain,
                 @NonNull final ICommonsList <String> aXsdEntries,
                 @Nullable final VersionSuggestion aVersionSuggestion)
  {
    ValueEnforcer.notNull (aErrors, "Errors");
    ValueEnforcer.notNull (aWarnings, "Warnings");
    ValueEnforcer.notNull (aInfos, "Infos");
    ValueEnforcer.notNull (aItems, "Items");
    ValueEnforcer.notNull (aXsdEntries, "XsdEntries");
    m_aErrors = new CommonsArrayList <> (aErrors);
    m_aWarnings = new CommonsArrayList <> (aWarnings);
    m_aInfos = new CommonsArrayList <> (aInfos);
    m_aItems = new CommonsArrayList <> (aItems);
    m_sVesXml = sVesXml;
    m_sMain = sMain;
    m_aXsdEntries = new CommonsArrayList <> (aXsdEntries);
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
  @ReturnsMutableCopy
  public ICommonsList <String> getAllErrors ()
  {
    return m_aErrors.getClone ();
  }

  @NonNull
  @ReturnsMutableCopy
  public ICommonsList <String> getAllWarnings ()
  {
    return m_aWarnings.getClone ();
  }

  @NonNull
  @ReturnsMutableCopy
  public ICommonsList <String> getAllInfos ()
  {
    return m_aInfos.getClone ();
  }

  /**
   * @return The artefacts in the order they are written: the resource first, the VES last. Empty
   *         if the check failed before the artefacts were known.
   */
  @NonNull
  @ReturnsMutableCopy
  public ICommonsList <XsdWizardPlanItem> getAllItems ()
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
   * @return The path of the main XML Schema inside the ZIP that is used. <code>null</code> for a
   *         single XSD or if it is not known.
   */
  @Nullable
  public String getMain ()
  {
    return m_sMain;
  }

  /**
   * @return The paths of all XML Schemas inside the uploaded ZIP, to select the main one from.
   *         Empty for a single XSD.
   */
  @NonNull
  @ReturnsMutableCopy
  public ICommonsList <String> getAllXsdEntries ()
  {
    return m_aXsdEntries.getClone ();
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
