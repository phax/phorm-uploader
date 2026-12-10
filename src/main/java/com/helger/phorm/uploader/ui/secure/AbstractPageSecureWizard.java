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
package com.helger.phorm.uploader.ui.secure;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Supplier;

import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

import com.helger.annotation.Nonempty;
import com.helger.base.string.StringHelper;
import com.helger.collection.commons.ICommonsList;
import com.helger.datetime.format.PDTFromString;
import com.helger.html.hc.html.forms.HCOptGroup;
import com.helger.html.hc.html.forms.HCOption;
import com.helger.html.hc.html.grouping.HCDiv;
import com.helger.html.hc.html.grouping.HCPre;
import com.helger.html.hc.html.grouping.HCUL;
import com.helger.html.hc.html.tabular.HCCol;
import com.helger.html.hc.impl.HCNodeList;
import com.helger.html.hc.impl.HCTextNode;
import com.helger.html.jscode.JSAssocArray;
import com.helger.html.jscode.JSExpr;
import com.helger.phorm.client.PhormVESID;
import com.helger.phorm.uploader.config.CApp;
import com.helger.phorm.uploader.phorm.PhormService;
import com.helger.phorm.uploader.phorm.PhormVESIDList;
import com.helger.phorm.uploader.repo.BaseVESCandidates;
import com.helger.phorm.uploader.repo.ERepositoryAccess;
import com.helger.phorm.uploader.repo.RepositoryAccessException;
import com.helger.phorm.uploader.repo.RepositoryEntry;
import com.helger.phorm.uploader.repo.RepositoryRegistry;
import com.helger.phorm.uploader.repo.VersionSuggestion;
import com.helger.phorm.uploader.repo.WizardPlan;
import com.helger.phorm.uploader.repo.WizardPlanItem;
import com.helger.phorm.uploader.repo.WizardResult;
import com.helger.phorm.uploader.repo.WizardStepResult;
import com.helger.phorm.uploader.text.EWizardText;
import com.helger.phorm.uploader.ui.AbstractAppWebPage;
import com.helger.photon.bootstrap5.form.BootstrapFormGroup;
import com.helger.photon.bootstrap5.table.BootstrapTable;
import com.helger.photon.bootstrap5.uictrls.datetimepicker.BootstrapDateTimePicker;
import com.helger.photon.bootstrap5.uictrls.select2.BootstrapSelect2;
import com.helger.photon.core.form.RequestField;
import com.helger.photon.security.login.LoggedInUserManager;
import com.helger.photon.security.util.SecurityHelper;
import com.helger.photon.uicore.page.WebPageExecutionContext;
import com.helger.scuba.phive.codelists.SpdxEntry;
import com.helger.scuba.phive.codelists.SpdxHelper;
import com.helger.text.display.IHasDisplayTextWithArgs;
import com.helger.web.fileupload.IFileItem;
import com.helger.web.scope.ISessionWebScope;
import com.helger.web.scope.mgr.WebScopeManager;

/**
 * The shared parts of the publishing wizards (XSD and Schematron/XSLT): the file that is kept in
 * the session between the check and the publish, the display of the check and of the result, and
 * the selection of the writable repositories.
 *
 * @author Philip Helger
 */
public abstract class AbstractPageSecureWizard extends AbstractAppWebPage
{
  protected static final String PARAM_REPO = "repo";
  protected static final String PARAM_GROUP = "group";
  protected static final String PARAM_ARTIFACT = "artifact";
  protected static final String PARAM_VERSION = "version";
  protected static final String PARAM_NAME = "name";
  protected static final String PARAM_RELEASED = "released";
  protected static final String PARAM_SPDX = "spdx";
  protected static final String PARAM_LICENSE_NAME = "licensename";
  protected static final String PARAM_REQUIRES = "requires";
  protected static final String PARAM_RES_ARTIFACT = "resartifact";
  protected static final String PARAM_RES_VERSION = "resversion";
  protected static final String PARAM_MAIN = "main";
  protected static final String PARAM_FILE = "file";
  protected static final String PARAM_CONFIRM = "confirm";
  protected static final String PARAM_PREFILL_VES = "prefillves";
  /** The name of the submit buttons */
  protected static final String PARAM_DO = "do";
  protected static final String DO_CHECK = "check";
  protected static final String DO_PUBLISH = "publish";
  protected static final String DO_PREFILL = "prefill";

  /**
   * The file of the wizard that is kept in the session, and the fingerprint of the input that was
   * checked successfully last.
   */
  protected static final class WizardDraft
  {
    private final String m_sUserID;
    final String m_sFileName;
    final byte [] m_aContent;
    String m_sCheckedFingerprint;

    WizardDraft (@Nullable final String sUserID, @NonNull final String sFileName, @NonNull final byte [] aContent)
    {
      m_sUserID = sUserID;
      m_sFileName = sFileName;
      m_aContent = aContent;
    }
  }

  protected AbstractPageSecureWizard (@NonNull @Nonempty final String sID, @NonNull final IHasDisplayTextWithArgs aName)
  {
    super (sID, aName);
  }

  @Nullable
  protected static final String getCurrentUserID ()
  {
    return LoggedInUserManager.getInstance ().getCurrentUserID ();
  }

  @NonNull
  private String _getSessionAttrName ()
  {
    return getClass ().getName () + ".draft";
  }

  @Nullable
  protected final WizardDraft getDraft ()
  {
    final ISessionWebScope aSessionScope = WebScopeManager.getSessionScope (false);
    if (aSessionScope != null &&
        aSessionScope.attrs ().getValue (_getSessionAttrName ()) instanceof final WizardDraft aDraft)
    {
      // Never use the file of somebody else
      if (StringHelper.isEmpty (aDraft.m_sUserID) || aDraft.m_sUserID.equals (getCurrentUserID ()))
        return aDraft;
    }
    return null;
  }

  protected final void setDraft (@NonNull final WizardDraft aDraft)
  {
    WebScopeManager.getSessionScope (true).attrs ().putIn (_getSessionAttrName (), aDraft);
  }

  protected final void clearDraft ()
  {
    final ISessionWebScope aSessionScope = WebScopeManager.getSessionScope (false);
    if (aSessionScope != null)
      aSessionScope.attrs ().remove (_getSessionAttrName ());
  }

  @NonNull
  protected static final HCUL list (@NonNull final ICommonsList <String> aTexts)
  {
    final HCUL ret = new HCUL ();
    for (final String sText : aTexts)
      ret.addItem (sText);
    return ret;
  }

  /**
   * Check the role and the repositories.
   *
   * @param aRoleError
   *        The text of the error if the current user does not have the role. May not be
   *        <code>null</code>.
   * @return The writable repositories, <code>null</code> if the wizard cannot be shown (the reason
   *         was added to the node list).
   */
  @Nullable
  protected final ICommonsList <RepositoryEntry> getWritableRepositoriesOrShowError (@NonNull final WebPageExecutionContext aWPEC,
                                                                                     @NonNull final IHasDisplayTextWithArgs aRoleError)
  {
    final HCNodeList aNodeList = aWPEC.getNodeList ();
    final Locale aDisplayLocale = aWPEC.getDisplayLocale ();

    // Also checked here, in addition to the display filter of the menu item
    if (!SecurityHelper.hasCurrentUserRole (CApp.ROLE_UPLOADER_ID))
    {
      aNodeList.addChild (error (aRoleError.getDisplayText (aDisplayLocale)));
      return null;
    }

    final ICommonsList <RepositoryEntry> aWritable = RepositoryRegistry.getInstance ()
                                                                       .getLoadResult ()
                                                                       .getAllEntries ()
                                                                       .getAll (x -> x.isOpen () &&
                                                                                     x.getWritable () != ERepositoryAccess.NO);
    if (aWritable.isEmpty ())
    {
      aNodeList.addChild (warnWithRepositoriesLink (aWPEC,
                                                    EWizardText.WARN_NO_WRITABLE_REPOSITORY_BEFORE,
                                                    EWizardText.WARN_NO_WRITABLE_REPOSITORY_AFTER));
      return null;
    }
    return aWritable;
  }

  protected final void showPlan (@NonNull final Locale aDisplayLocale,
                                 @NonNull final HCNodeList aNodeList,
                                 @NonNull final WizardPlan aPlan)
  {
    if (aPlan.getAllErrors ().isNotEmpty ())
      aNodeList.addChild (error (new HCDiv ().addChild (EWizardText.PLAN_ERRORS.getDisplayText (aDisplayLocale))
                                             .addChild (list (aPlan.getAllErrors (aDisplayLocale)))));
    if (aPlan.getAllWarnings ().isNotEmpty ())
      aNodeList.addChild (warn (new HCDiv ().addChild (EWizardText.PLAN_WARNINGS.getDisplayText (aDisplayLocale))
                                            .addChild (list (aPlan.getAllWarnings (aDisplayLocale)))));
    if (aPlan.getAllInfos ().isNotEmpty ())
      aNodeList.addChild (info (list (aPlan.getAllInfos (aDisplayLocale))));

    if (aPlan.getAllItems ().isNotEmpty ())
    {
      final BootstrapTable aTable = new BootstrapTable (HCCol.star (),
                                                        HCCol.star (),
                                                        HCCol.star (),
                                                        HCCol.star (),
                                                        HCCol.star ());
      aTable.addHeaderRow ()
            .addCells (EWizardText.TH_STEP.getDisplayText (aDisplayLocale),
                       EWizardText.TH_ARTEFACT.getDisplayText (aDisplayLocale),
                       EWizardText.TH_SIZE.getDisplayText (aDisplayLocale),
                       EWizardText.TH_SHA256.getDisplayText (aDisplayLocale),
                       EWizardText.TH_STATE.getDisplayText (aDisplayLocale));
      int nStep = 0;
      for (final WizardPlanItem aItem : aPlan.getAllItems ())
      {
        ++nStep;
        aTable.addBodyRow ()
              .addCells ((aItem.isVES () ? EWizardText.PLAN_STEP_VES : EWizardText.PLAN_STEP_RESOURCE)
                                                                                                      .getDisplayTextWithArgs (aDisplayLocale,
                                                                                                                               Integer.toString (nStep)),
                         aItem.getCoordinate () + " " + aItem.getFileExt (),
                         EWizardText.PLAN_SIZE.getDisplayTextWithArgs (aDisplayLocale,
                                                                       Long.toString (aItem.getSize ())),
                         aItem.getSha256 (),
                         aItem.getState ().getDisplayText (aDisplayLocale));
      }
      aNodeList.addChild (new HCDiv ().addChild (EWizardText.PLAN_WHAT_IS_WRITTEN.getDisplayText (aDisplayLocale)));
      aNodeList.addChild (aTable);
    }
    if (aPlan.getVesXml () != null)
    {
      aNodeList.addChild (new HCDiv ().addChild (EWizardText.PLAN_GENERATED_VES.getDisplayText (aDisplayLocale)));
      aNodeList.addChild (new HCPre ().addChild (aPlan.getVesXml ()));
    }
    if (aPlan.isOK ())
    {
      if (aPlan.isNothingToDo ())
        aNodeList.addChild (success (EWizardText.PLAN_NOTHING_TO_DO.getDisplayText (aDisplayLocale)));
      else
        if (aPlan.isOverwriteConfirmationNeeded ())
          aNodeList.addChild (warn (EWizardText.PLAN_OVERWRITE_CONFIRM.getDisplayText (aDisplayLocale)));
        else
          aNodeList.addChild (success (EWizardText.PLAN_ALL_OK.getDisplayText (aDisplayLocale)));
    }
  }

  protected final void showResult (@NonNull final WebPageExecutionContext aWPEC,
                                   @NonNull final HCNodeList aNodeList,
                                   @NonNull final WizardResult aResult)
  {
    final Locale aDisplayLocale = aWPEC.getDisplayLocale ();
    final HCDiv aBox = new HCDiv ().addChild (aResult.getOutcome ().getDisplayText (aDisplayLocale) +
                                              ": " +
                                              aResult.getMessage (aDisplayLocale));
    if (aResult.getAllSteps ().isNotEmpty ())
    {
      final BootstrapTable aTable = new BootstrapTable (HCCol.star (), HCCol.star (), HCCol.star ());
      aTable.addHeaderRow ()
            .addCells (EWizardText.TH_ARTEFACT.getDisplayText (aDisplayLocale),
                       EWizardText.TH_RESULT.getDisplayText (aDisplayLocale),
                       EWizardText.TH_DETAILS.getDisplayText (aDisplayLocale));
      for (final WizardStepResult aStep : aResult.getAllSteps ())
        aTable.addBodyRow ()
              .addCells (aStep.getItem ().getCoordinate () + " " + aStep.getItem ().getFileExt (),
                         aStep.getState ().getDisplayText (aDisplayLocale),
                         aStep.getMessage (aDisplayLocale) == null ? "" : aStep.getMessage (aDisplayLocale));
      aBox.addChild (aTable);
    }
    if (aResult.getOutcome ().isSuccess ())
    {
      aNodeList.addChild (success (aBox));
      PhormUI.addReloadPart (aNodeList, aWPEC, aWPEC.params ().getAsStringTrimmed (PARAM_REPO));
    }
    else
    {
      aNodeList.addChild (error (aBox));
      if (aResult.getPlan ().getAllErrors ().isNotEmpty ())
        aNodeList.addChild (error (new HCDiv ().addChild (EWizardText.RESULT_PROBLEMS.getDisplayText (aDisplayLocale))
                                               .addChild (list (aResult.getPlan ().getAllErrors (aDisplayLocale)))));
    }
  }

  /**
   * Get the file of the wizard: a newly selected file replaces the one of the session, else the one
   * of the session is used.
   *
   * @param aWPEC
   *        The context. May not be <code>null</code>.
   * @param aActionNodes
   *        The node list that receives the errors. May not be <code>null</code>.
   * @param nMaxSize
   *        The maximum size of the file in bytes.
   * @param aFileKinds
   *        The text for the error message if there is no file, e.g. <code>an .xsd or .zip
   *        file</code>. May not be <code>null</code>.
   * @return <code>null</code> if there is no usable file (the error was added to the node list).
   */
  @Nullable
  protected final WizardDraft getDraftOrShowError (@NonNull final WebPageExecutionContext aWPEC,
                                                   @NonNull final HCNodeList aActionNodes,
                                                   final long nMaxSize,
                                                   @NonNull final IHasDisplayTextWithArgs aFileKinds)
  {
    final Locale aDisplayLocale = aWPEC.getDisplayLocale ();
    WizardDraft aDraft = getDraft ();
    final IFileItem aFile = aWPEC.params ().getAsFileItem (PARAM_FILE);
    if (aFile != null && StringHelper.isNotEmpty (aFile.getNameSecure ()))
    {
      if (aFile.getSize () > nMaxSize)
      {
        aActionNodes.addChild (error (EWizardText.ERR_FILE_TOO_LARGE.getDisplayTextWithArgs (aDisplayLocale,
                                                                                             Long.toString (aFile.getSize ()),
                                                                                             Long.toString (nMaxSize))));
        return null;
      }
      final byte [] aBytes = aFile.directGet ();
      if (aBytes == null)
      {
        aActionNodes.addChild (error (EWizardText.ERR_FILE_NOT_READ.getDisplayText (aDisplayLocale)));
        return null;
      }
      aDraft = new WizardDraft (getCurrentUserID (), aFile.getNameSecure (), aBytes);
      setDraft (aDraft);
    }

    if (aDraft == null)
      aActionNodes.addChild (error (EWizardText.ERR_NO_FILE.getDisplayTextWithArgs (aDisplayLocale,
                                                                                    aFileKinds.getDisplayText (aDisplayLocale),
                                                                                    Long.toString (nMaxSize))));
    return aDraft;
  }

  /**
   * Run the check or the publish of a wizard. A publish is only accepted for the input that was
   * checked successfully.
   *
   * @param aWPEC
   *        The context. May not be <code>null</code>.
   * @param aActionNodes
   *        The node list that receives the output. May not be <code>null</code>.
   * @param sDo
   *        {@link #DO_CHECK} or {@link #DO_PUBLISH}. May not be <code>null</code>.
   * @param aDraft
   *        The file. May not be <code>null</code>.
   * @param sFingerprint
   *        The fingerprint of the current input. May not be <code>null</code>.
   * @param aPlanSupplier
   *        Runs the check. May not be <code>null</code>.
   * @param aCommitFunction
   *        Runs the publish with the confirmation of the overwrite. May not be <code>null</code>.
   * @return The plan that was shown, <code>null</code> if nothing was run.
   */
  @Nullable
  protected final WizardPlan runCheckOrPublish (@NonNull final WebPageExecutionContext aWPEC,
                                                @NonNull final HCNodeList aActionNodes,
                                                @NonNull final String sDo,
                                                @NonNull final WizardDraft aDraft,
                                                @NonNull final String sFingerprint,
                                                @NonNull final Supplier <WizardPlan> aPlanSupplier,
                                                @NonNull final Function <Boolean, WizardResult> aCommitFunction)
  {
    if (DO_CHECK.equals (sDo))
    {
      final WizardPlan aPlan = aPlanSupplier.get ();
      aDraft.m_sCheckedFingerprint = aPlan.isOK () ? sFingerprint : null;
      showPlan (aWPEC.getDisplayLocale (), aActionNodes, aPlan);
      return aPlan;
    }

    // Publish: only what was checked
    if (!sFingerprint.equals (aDraft.m_sCheckedFingerprint))
    {
      aActionNodes.addChild (error (EWizardText.ERR_NOT_CHECKED.getDisplayText (aWPEC.getDisplayLocale ())));
      return null;
    }
    final WizardResult aResult = aCommitFunction.apply (Boolean.valueOf (aWPEC.params ()
                                                                              .isCheckBoxChecked (PARAM_CONFIRM,
                                                                                                  false)));
    showResult (aWPEC, aActionNodes, aResult);
    if (aResult.getOutcome ().isSuccess ())
      clearDraft ();
    else
    {
      // Another check is needed before the next attempt
      aDraft.m_sCheckedFingerprint = null;
    }
    return aResult.getPlan ();
  }

  /**
   * The select list of the base VES: a Select2 that searches the offered VES while typing and also
   * accepts any other value that is typed and confirmed (tags).
   */
  private static final class BaseVESSelect extends BootstrapSelect2
  {
    private final String m_sPlaceholder;

    BaseVESSelect (@NonNull final RequestField aRF, @NonNull final String sPlaceholder)
    {
      super (aRF);
      m_sPlaceholder = sPlaceholder;
    }

    @Override
    protected JSAssocArray getSelect2InvocationOptions ()
    {
      final JSAssocArray ret = super.getSelect2InvocationOptions ();
      // Any value can be typed, but only one that looks like a VESID (groupID:artifactID:version)
      // is
      // offered as new value, and after the matching entries: otherwise the text that is typed to
      // search would be the first hit and be taken by Enter instead of the VES that was meant
      ret.add ("tags", true);
      ret.add ("createTag",
               JSExpr.direct ("function(p){var t=$.trim(p.term);return /^[^:\\s]+:[^:\\s]+:[^:\\s]+$/.test(t)?{id:t,text:t}:null;}"));
      ret.add ("insertTag", JSExpr.direct ("function(d,t){d.push(t);}"));
      ret.add ("allowClear", true);
      ret.add ("placeholder", m_sPlaceholder);
      ret.add ("width", "100%");
      return ret;
    }
  }

  /**
   * Create the form group of the base VES. The select list offers the VES of the selected
   * repository and the rule sets built into phorm (if phorm is connected) and searches them while
   * typing; any other value can still be typed and confirmed.
   *
   * @param aDisplayLocale
   *        The locale to resolve the texts in. May not be <code>null</code>.
   * @param sRequires
   *        The current value. May be <code>null</code>.
   * @param sRepoID
   *        The ID of the selected repository. May be <code>null</code>.
   * @return The form group. Never <code>null</code>.
   */
  @NonNull
  protected static final BootstrapFormGroup createBaseVESFormGroup (@NonNull final Locale aDisplayLocale,
                                                                    @Nullable final String sRequires,
                                                                    @Nullable final String sRepoID)
  {
    final BaseVESSelect aSelect = new BaseVESSelect (new RequestField (PARAM_REQUIRES, sRequires),
                                                     EWizardText.OPTION_BASE_VES_NONE.getDisplayText (aDisplayLocale));
    // The empty option is the placeholder and the way to clear the selection
    aSelect.addOption ("", EWizardText.OPTION_BASE_VES_NONE.getDisplayText (aDisplayLocale));

    final Set <String> aOffered = new HashSet <> ();
    int nSuggestions = 0;

    // VES of the same repository
    if (StringHelper.isNotEmpty (sRepoID))
    {
      try
      {
        HCOptGroup aGroup = null;
        for (final String sVESID : RepositoryRegistry.getInstance ()
                                                     .withReadAccess (sRepoID, BaseVESCandidates::getVESIDs))
          if (aOffered.add (sVESID))
          {
            if (aGroup == null)
            {
              aGroup = new HCOptGroup ().setLabel (EWizardText.OPTION_THIS_REPOSITORY.getDisplayText (aDisplayLocale));
              aSelect.addOptionGroup (aGroup);
            }
            // The selection of the request is not applied to the options inside a group
            aGroup.addChild (new HCOption ().setValue (sVESID)
                                            .setSelected (sVESID.equals (sRequires))
                                            .addChild (new HCTextNode (sVESID)));
            ++nSuggestions;
          }
      }
      catch (final RepositoryAccessException | RuntimeException ex)
      {
        // Only suggestions
      }
    }

    // Rule sets built into phorm
    final PhormService aPhorm = PhormService.getInstance ();
    final StringBuilder sHelp = new StringBuilder ().append (EWizardText.HELP_BASE_VES.getDisplayText (aDisplayLocale));
    if (aPhorm.isConfigured ())
    {
      final PhormVESIDList aList = aPhorm.getVESIDs ();
      if (aList.isAvailable ())
      {
        HCOptGroup aGroup = null;
        for (final PhormVESID aVESID : aList.getAllBuiltIn ())
          if (!aVESID.isDeprecated () && aOffered.add (aVESID.getVESID ().getAsSingleID ()))
          {
            if (aGroup == null)
            {
              aGroup = new HCOptGroup ().setLabel (EWizardText.OPTION_BUILT_IN.getDisplayText (aDisplayLocale));
              aSelect.addOptionGroup (aGroup);
            }
            aGroup.addChild (new HCOption ().setValue (aVESID.getVESID ().getAsSingleID ())
                                            .setSelected (aVESID.getVESID ().getAsSingleID ().equals (sRequires))
                                            .addChild (new HCTextNode (aVESID.getVESID ().getAsSingleID ())));
            ++nSuggestions;
          }
        sHelp.append (" ").append (EWizardText.HELP_BASE_VES_BOTH.getDisplayText (aDisplayLocale));
      }
      else
        sHelp.append (" ")
             .append (EWizardText.HELP_BASE_VES_UNAVAILABLE.getDisplayTextWithArgs (aDisplayLocale,
                                                                                    aList.getMessage ()));
    }
    else
      sHelp.append (" ").append (EWizardText.HELP_BASE_VES_NOT_CONFIGURED.getDisplayText (aDisplayLocale));
    if (nSuggestions > 0)
      sHelp.append (" ").append (EWizardText.HELP_BASE_VES_SUGGESTIONS.getDisplayText (aDisplayLocale));

    // A value that is not offered (typed before, or from a prefill) must not get lost
    if (StringHelper.isNotEmpty (sRequires) && !aOffered.contains (sRequires))
      aSelect.addOption (sRequires, sRequires);

    return new BootstrapFormGroup ().setLabel (EWizardText.LABEL_BASE_VES.getDisplayText (aDisplayLocale))
                                    .setCtrl (aSelect)
                                    .setHelpText (sHelp.toString ());
  }

  /**
   * Get the release date from the request. The date picker posts the date in the format of the
   * display locale, but the services expect <code>yyyy-MM-dd</code>.
   *
   * @param aWPEC
   *        The execution context. May not be <code>null</code>.
   * @return The ISO date, an unparsable text as is (the service reports it) or <code>null</code> /
   *         empty if there is none.
   */
  @Nullable
  protected static final String getReleasedFromRequest (@NonNull final WebPageExecutionContext aWPEC)
  {
    final String sValue = aWPEC.params ().getAsStringTrimmed (PARAM_RELEASED);
    if (StringHelper.isEmpty (sValue))
      return sValue;
    try
    {
      // Already ISO
      return LocalDate.parse (sValue).toString ();
    }
    catch (final DateTimeParseException ex)
    {
      // Locale specific format of the picker
      final LocalDate aDate = PDTFromString.getLocalDateFromString (sValue, aWPEC.getDisplayLocale ());
      return aDate != null ? aDate.toString () : sValue;
    }
  }

  /**
   * Create the form group of the release date with a date picker.
   *
   * @param aDisplayLocale
   *        The locale to resolve the texts in. May not be <code>null</code>.
   * @param sReleased
   *        The current value in the format <code>yyyy-MM-dd</code>. May be <code>null</code>.
   * @return The form group. Never <code>null</code>.
   */
  @NonNull
  protected static final BootstrapFormGroup createReleasedFormGroup (@NonNull final Locale aDisplayLocale,
                                                                     @Nullable final String sReleased)
  {
    LocalDate aDate = null;
    if (StringHelper.isNotEmpty (sReleased))
      try
      {
        aDate = LocalDate.parse (sReleased);
      }
      catch (final DateTimeParseException ex)
      {
        // An invalid text was already reported by the check
      }
    final BootstrapDateTimePicker aPicker = BootstrapDateTimePicker.create (PARAM_RELEASED, aDate, aDisplayLocale);
    aPicker.setShowClear (true);
    return new BootstrapFormGroup ().setLabel (EWizardText.LABEL_RELEASED.getDisplayText (aDisplayLocale))
                                    .setCtrl (aPicker)
                                    .setHelpText (EWizardText.HELP_RELEASED.getDisplayText (aDisplayLocale));
  }

  /**
   * Create the form group of the license SPDX ID: a searchable select list of all SPDX licenses,
   * "not applicable" (no value) is the default.
   *
   * @param aDisplayLocale
   *        The locale to resolve the texts in. May not be <code>null</code>.
   * @param sSpdx
   *        The current value. May be <code>null</code>.
   * @return The form group. Never <code>null</code>.
   */
  @NonNull
  protected static final BootstrapFormGroup createSpdxFormGroup (@NonNull final Locale aDisplayLocale,
                                                                 @Nullable final String sSpdx)
  {
    final ICommonsList <SpdxEntry> aLicenses = SpdxHelper.getAllSpdxEntries ();

    // The IDs are case insensitive, the option value is the ID of the list
    String sSelected = null;
    if (StringHelper.isNotEmpty (sSpdx))
    {
      for (final SpdxEntry aLicense : aLicenses)
        if (aLicense.getID ().equalsIgnoreCase (sSpdx))
        {
          sSelected = aLicense.getID ();
          break;
        }
      if (sSelected == null)
        sSelected = sSpdx;
    }

    final BootstrapSelect2 aSelect = new BootstrapSelect2 (new RequestField (PARAM_SPDX, sSelected));
    aSelect.addOption ("", EWizardText.OPTION_SPDX_NONE.getDisplayText (aDisplayLocale));
    boolean bFound = false;
    for (final SpdxEntry aLicense : aLicenses)
    {
      aSelect.addOption (aLicense.getID (), aLicense.getID () + " - " + aLicense.getName ());
      if (aLicense.getID ().equals (sSelected))
        bFound = true;
    }
    // An unknown value must not get lost, the check reports it
    if (sSelected != null && !bFound)
      aSelect.addOption (sSelected, sSelected);

    return new BootstrapFormGroup ().setLabel (EWizardText.LABEL_SPDX.getDisplayText (aDisplayLocale))
                                    .setCtrl (aSelect)
                                    .setHelpText (EWizardText.HELP_SPDX.getDisplayText (aDisplayLocale));
  }

  @Nullable
  protected static final String getSuggestionText (@NonNull final Locale aDisplayLocale,
                                                   @Nullable final VersionSuggestion aSuggestion)
  {
    if (aSuggestion == null)
      return null;
    if (aSuggestion.getBase () == null)
      return EWizardText.SUGGEST_NO_RELEASE.getDisplayTextWithArgs (aDisplayLocale, aSuggestion.getNextMajor ());
    return EWizardText.SUGGEST_BASE.getDisplayTextWithArgs (aDisplayLocale,
                                                            aSuggestion.getBase (),
                                                            aSuggestion.getNextMicro (),
                                                            aSuggestion.getNextMinor (),
                                                            aSuggestion.getNextMajor ());
  }
}
