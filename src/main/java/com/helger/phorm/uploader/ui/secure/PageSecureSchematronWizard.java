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

import java.util.Locale;

import org.jspecify.annotations.NonNull;

import com.helger.annotation.Nonempty;
import com.helger.base.string.StringHelper;
import com.helger.collection.commons.ICommonsList;
import com.helger.html.hc.html.forms.HCCheckBox;
import com.helger.html.hc.html.forms.HCEdit;
import com.helger.html.hc.html.grouping.HCDiv;
import com.helger.html.hc.html.textlevel.HCCode;
import com.helger.html.hc.impl.HCNodeList;
import com.helger.phorm.uploader.config.AppSettings;
import com.helger.phorm.uploader.repo.ESchematronWizardEngine;
import com.helger.phorm.uploader.repo.ESchematronWizardMode;
import com.helger.phorm.uploader.repo.RepositoryEntry;
import com.helger.phorm.uploader.repo.SchematronWizardRequest;
import com.helger.phorm.uploader.repo.SchematronWizardService;
import com.helger.phorm.uploader.repo.VersionSuggestion;
import com.helger.phorm.uploader.repo.WizardPlan;
import com.helger.phorm.uploader.repo.WizardPrefill;
import com.helger.phorm.uploader.text.EWizardText;
import com.helger.photon.bootstrap5.button.BootstrapSubmitButton;
import com.helger.photon.bootstrap5.form.BootstrapForm;
import com.helger.photon.bootstrap5.form.BootstrapFormGroup;
import com.helger.photon.bootstrap5.uictrls.ext.BootstrapFileUpload;
import com.helger.photon.core.form.RequestField;
import com.helger.photon.core.form.RequestFieldBoolean;
import com.helger.photon.uicore.html.select.HCExtSelect;
import com.helger.photon.uicore.page.WebPageExecutionContext;

/**
 * The wizard "Publish Schematron / XSLT": upload a Schematron (or a ZIP with a Schematron and the
 * files it includes) or an XSLT and get the VES generated and uploaded in the background. The steps
 * are those of the wizard "Publish XSD": input (optionally prefilled from an existing VES), check
 * (pre-flight validation and a preview, nothing is written), publish (only for the input that was
 * checked successfully; the resource is written first and the VES last). The mode selects what is
 * uploaded: the Schematron as it is, the Schematron transpiled to an XSLT, or an XSLT as it is.
 *
 * @author Philip Helger
 */
public final class PageSecureSchematronWizard extends AbstractPageSecureWizard
{
  private static final String PARAM_MODE = "mode";
  private static final String PARAM_ENGINE = "engine";

  public PageSecureSchematronWizard (@NonNull @Nonempty final String sID)
  {
    super (sID, EWizardText.PAGE_NAME_SCHEMATRON);
  }

  @Override
  protected void fillContent (@NonNull final WebPageExecutionContext aWPEC)
  {
    final HCNodeList aNodeList = aWPEC.getNodeList ();
    final Locale aDisplayLocale = aWPEC.getDisplayLocale ();

    final ICommonsList <RepositoryEntry> aWritable = getWritableRepositoriesOrShowError (aWPEC,
                                                                                         EWizardText.ERR_ROLE_SCHEMATRON);
    if (aWritable == null)
      return;

    final SchematronWizardService aService = SchematronWizardService.createDefault ();
    final boolean bPost = isPostWithValidNonce (aWPEC);
    final String sDo = bPost ? aWPEC.params ().getAsStringTrimmed (PARAM_DO) : null;
    final long nMaxSize = AppSettings.getUploadMaxSize ();

    // The values of the form: from the request or, for the prefill, from the existing VES
    String sRepoID = aWPEC.params ().getAsStringTrimmed (PARAM_REPO);
    if (StringHelper.isEmpty (sRepoID))
      sRepoID = aWritable.getFirstOrNull ().getID ();
    String sGroup = aWPEC.params ().getAsStringTrimmed (PARAM_GROUP);
    String sArtifact = aWPEC.params ().getAsStringTrimmed (PARAM_ARTIFACT);
    String sVersion = aWPEC.params ().getAsStringTrimmed (PARAM_VERSION);
    String sName = aWPEC.params ().getAsStringTrimmed (PARAM_NAME);
    String sReleased = aWPEC.params ().getAsStringTrimmed (PARAM_RELEASED);
    String sSpdx = aWPEC.params ().getAsStringTrimmed (PARAM_SPDX);
    String sLicenseName = aWPEC.params ().getAsStringTrimmed (PARAM_LICENSE_NAME);
    String sRequires = aWPEC.params ().getAsStringTrimmed (PARAM_REQUIRES);
    String sResArtifact = aWPEC.params ().getAsStringTrimmed (PARAM_RES_ARTIFACT);
    final String sResVersion = aWPEC.params ().getAsStringTrimmed (PARAM_RES_VERSION);
    final String sMain = aWPEC.params ().getAsStringTrimmed (PARAM_MAIN);
    String sModeID = aWPEC.params ().getAsStringTrimmed (PARAM_MODE);
    String sEngineID = aWPEC.params ().getAsStringTrimmed (PARAM_ENGINE);
    if (StringHelper.isEmpty (sEngineID))
      sEngineID = ESchematronWizardEngine.DEFAULT.getID ();

    // Result of the actions
    final HCNodeList aActionNodes = new HCNodeList ();
    WizardPlan aLastPlan = null;

    if (DO_PREFILL.equals (sDo))
    {
      final String sPrefillVes = aWPEC.params ().getAsStringTrimmed (PARAM_PREFILL_VES);
      final WizardPrefill aPrefill = aService.loadPrefill (sRepoID, sPrefillVes);
      if (aPrefill.isSuccess ())
      {
        sGroup = aPrefill.getGroupID ();
        sArtifact = aPrefill.getArtifactID ();
        // The version is not taken over: an existing version cannot be written again
        sVersion = null;
        sName = aPrefill.getName ();
        sReleased = aPrefill.getReleased ();
        sSpdx = aPrefill.getLicenseSpdxID ();
        sLicenseName = aPrefill.getLicenseName ();
        sRequires = aPrefill.getRequires ();
        sResArtifact = aPrefill.getResourceArtifactID ();
        // The VES does not tell if the XSLT was transpiled: the mode follows the file
        sModeID = null;
        if (aPrefill.getEngine () != null)
          sEngineID = aPrefill.getEngine ();
        aActionNodes.addChild (info (EWizardText.INFO_PREFILLED_SCHEMATRON.getDisplayTextWithArgs (aDisplayLocale,
                                                                                                   sPrefillVes)));
      }
      else
        aActionNodes.addChild (error (aPrefill.getError (aDisplayLocale)));
    }
    else
      if (bPost && (DO_CHECK.equals (sDo) || DO_PUBLISH.equals (sDo)))
      {
        // The file: a new one replaces the one of the session
        final WizardDraft aDraft = getDraftOrShowError (aWPEC,
                                                        aActionNodes,
                                                        nMaxSize,
                                                        EWizardText.FILE_KINDS_SCHEMATRON);
        if (aDraft != null)
        {
          final SchematronWizardRequest aRequest = new SchematronWizardRequest (ESchematronWizardMode.getFromIDOrNull (sModeID),
                                                                                ESchematronWizardEngine.getFromIDOrNull (sEngineID),
                                                                                sRepoID,
                                                                                sGroup,
                                                                                sArtifact,
                                                                                sVersion,
                                                                                sName,
                                                                                sReleased,
                                                                                sSpdx,
                                                                                sLicenseName,
                                                                                sRequires,
                                                                                sResArtifact,
                                                                                sResVersion,
                                                                                sMain,
                                                                                aDraft.m_sFileName,
                                                                                aDraft.m_aContent);
          aLastPlan = runCheckOrPublish (aWPEC,
                                         aActionNodes,
                                         sDo,
                                         aDraft,
                                         aRequest.getFingerprint (),
                                         () -> aService.plan (aRequest),
                                         bConfirm -> aService.commit (aRequest, bConfirm.booleanValue ()));
        }
      }

    aNodeList.addChild (aActionNodes);

    // Prefill from an existing VES
    final BootstrapForm aPrefillForm = createFormSelfWithNonce (aWPEC);
    aPrefillForm.addChild (new HCDiv ().addChild (EWizardText.PREFILL_INTRO.getDisplayText (aDisplayLocale)));
    final HCExtSelect aPrefillRepoSelect = new HCExtSelect (new RequestField (PARAM_REPO, sRepoID));
    for (final RepositoryEntry aOne : aWritable)
      aPrefillRepoSelect.addOption (aOne.getID (), aOne.getID () + " (" + aOne.getType () + ")");
    aPrefillForm.addFormGroup (new BootstrapFormGroup ().setLabel (EWizardText.LABEL_REPOSITORY.getDisplayText (aDisplayLocale))
                                                        .setCtrl (aPrefillRepoSelect));
    aPrefillForm.addFormGroup (new BootstrapFormGroup ().setLabel (EWizardText.LABEL_EXISTING_VES.getDisplayText (aDisplayLocale))
                                                        .setCtrl (new HCEdit (new RequestField (PARAM_PREFILL_VES, "")))
                                                        .setHelpText (EWizardText.HELP_PREFILL_SCHEMATRON.getDisplayText (aDisplayLocale)));
    aPrefillForm.addChild (new BootstrapSubmitButton ().addChild (EWizardText.BUTTON_PREFILL.getDisplayText (aDisplayLocale))
                                                       .setName (PARAM_DO)
                                                       .setValue (DO_PREFILL));
    aNodeList.addChild (aPrefillForm);

    // The wizard form
    final BootstrapForm aForm = createFormSelfWithNonce (aWPEC);
    aForm.setEncTypeFileUpload ();
    aForm.addChild (new HCDiv ().addChild (EWizardText.INTRO_SCHEMATRON_1.getDisplayText (aDisplayLocale))
                                .addChild (new HCCode ().addChild (".sch"))
                                .addChild (EWizardText.INTRO_SCHEMATRON_2.getDisplayText (aDisplayLocale))
                                .addChild (new HCCode ().addChild (".zip"))
                                .addChild (EWizardText.INTRO_SCHEMATRON_3.getDisplayText (aDisplayLocale))
                                .addChild (new HCCode ().addChild (".xslt"))
                                .addChild (" " + EWizardText.INTRO_SCHEMATRON_OR.getDisplayText (aDisplayLocale) + " ")
                                .addChild (new HCCode ().addChild (".xsl"))
                                .addChild (EWizardText.INTRO_SCHEMATRON_4.getDisplayText (aDisplayLocale)));
    aForm.addChild (info (EWizardText.INFO_SCHEMATRON.getDisplayTextWithArgs (aDisplayLocale,
                                                                              Long.toString (nMaxSize))));

    final HCExtSelect aRepoSelect = new HCExtSelect (new RequestField (PARAM_REPO, sRepoID));
    for (final RepositoryEntry aOne : aWritable)
      aRepoSelect.addOption (aOne.getID (), aOne.getID () + " (" + aOne.getType () + ")");
    aForm.addFormGroup (new BootstrapFormGroup ().setLabelMandatory (EWizardText.LABEL_REPOSITORY.getDisplayText (aDisplayLocale))
                                                 .setCtrl (aRepoSelect));
    aForm.addFormGroup (new BootstrapFormGroup ().setLabelMandatory (EWizardText.LABEL_GROUP_ID.getDisplayText (aDisplayLocale))
                                                 .setCtrl (new HCEdit (new RequestField (PARAM_GROUP, sGroup)))
                                                 .setHelpText (EWizardText.HELP_GROUP_ID.getDisplayText (aDisplayLocale)));
    aForm.addFormGroup (new BootstrapFormGroup ().setLabelMandatory (EWizardText.LABEL_VES_ARTIFACT_ID.getDisplayText (aDisplayLocale))
                                                 .setCtrl (new HCEdit (new RequestField (PARAM_ARTIFACT, sArtifact))));

    final VersionSuggestion aSuggestion = aLastPlan != null && aLastPlan.getVersionSuggestion () != null ? aLastPlan
                                                                                                                    .getVersionSuggestion ()
                                                                                                         : aService.suggestVersion (sRepoID,
                                                                                                                                    sGroup,
                                                                                                                                    sArtifact);
    final String sSuggestionText = getSuggestionText (aDisplayLocale, aSuggestion);
    aForm.addFormGroup (new BootstrapFormGroup ().setLabelMandatory (EWizardText.LABEL_VES_VERSION.getDisplayText (aDisplayLocale))
                                                 .setCtrl (new HCEdit (new RequestField (PARAM_VERSION, sVersion)))
                                                 .setHelpText (EWizardText.HELP_VERSION.getDisplayText (aDisplayLocale) +
                                                               (sSuggestionText == null ? "" : " " + sSuggestionText)));
    aForm.addFormGroup (new BootstrapFormGroup ().setLabelMandatory (EWizardText.LABEL_NAME.getDisplayText (aDisplayLocale))
                                                 .setCtrl (new HCEdit (new RequestField (PARAM_NAME, sName)))
                                                 .setHelpText (EWizardText.HELP_NAME.getDisplayText (aDisplayLocale)));

    // What is done with the file
    final HCExtSelect aModeSelect = new HCExtSelect (new RequestField (PARAM_MODE, sModeID == null ? "" : sModeID));
    aModeSelect.addOption ("", EWizardText.OPTION_MODE_FROM_FILE.getDisplayText (aDisplayLocale));
    for (final ESchematronWizardMode eMode : ESchematronWizardMode.values ())
      aModeSelect.addOption (eMode.getID (), eMode.getDisplayText (aDisplayLocale));
    aForm.addFormGroup (new BootstrapFormGroup ().setLabel (EWizardText.LABEL_MODE.getDisplayText (aDisplayLocale))
                                                 .setCtrl (aModeSelect)
                                                 .setHelpText (EWizardText.HELP_MODE.getDisplayText (aDisplayLocale)));
    final HCExtSelect aEngineSelect = new HCExtSelect (new RequestField (PARAM_ENGINE, sEngineID));
    for (final ESchematronWizardEngine eEngine : ESchematronWizardEngine.values ())
      aEngineSelect.addOption (eEngine.getID (), eEngine.getDisplayText ());
    aForm.addFormGroup (new BootstrapFormGroup ().setLabel (EWizardText.LABEL_ENGINE.getDisplayText (aDisplayLocale))
                                                 .setCtrl (aEngineSelect)
                                                 .setHelpText (EWizardText.HELP_ENGINE.getDisplayText (aDisplayLocale)));

    aForm.addFormGroup (new BootstrapFormGroup ().setLabel (EWizardText.LABEL_RELEASED.getDisplayText (aDisplayLocale))
                                                 .setCtrl (new HCEdit (new RequestField (PARAM_RELEASED, sReleased)))
                                                 .setHelpText (EWizardText.HELP_RELEASED.getDisplayText (aDisplayLocale)));
    aForm.addFormGroup (new BootstrapFormGroup ().setLabel (EWizardText.LABEL_SPDX.getDisplayText (aDisplayLocale))
                                                 .setCtrl (new HCEdit (new RequestField (PARAM_SPDX, sSpdx)))
                                                 .setHelpText (EWizardText.HELP_SPDX.getDisplayText (aDisplayLocale)));
    aForm.addFormGroup (new BootstrapFormGroup ().setLabel (EWizardText.LABEL_LICENSE_NAME.getDisplayText (aDisplayLocale))
                                                 .setCtrl (new HCEdit (new RequestField (PARAM_LICENSE_NAME,
                                                                                         sLicenseName)))
                                                 .setHelpText (EWizardText.HELP_LICENSE_NAME.getDisplayText (aDisplayLocale)));
    aForm.addFormGroup (createBaseVESFormGroup (aDisplayLocale, sRequires, sRepoID));
    aForm.addFormGroup (new BootstrapFormGroup ().setLabel (EWizardText.LABEL_RES_ARTIFACT_ID.getDisplayText (aDisplayLocale))
                                                 .setCtrl (new HCEdit (new RequestField (PARAM_RES_ARTIFACT,
                                                                                         sResArtifact)))
                                                 .setHelpText (EWizardText.HELP_RES_ARTIFACT_ID_SCHEMATRON.getDisplayText (aDisplayLocale)));
    aForm.addFormGroup (new BootstrapFormGroup ().setLabel (EWizardText.LABEL_RES_VERSION.getDisplayText (aDisplayLocale))
                                                 .setCtrl (new HCEdit (new RequestField (PARAM_RES_VERSION,
                                                                                         sResVersion)))
                                                 .setHelpText (EWizardText.HELP_RES_VERSION.getDisplayText (aDisplayLocale)));

    final WizardDraft aCurrentDraft = getDraft ();
    String sMainHelp = EWizardText.HELP_MAIN_SCHEMATRON.getDisplayText (aDisplayLocale);
    if (aLastPlan != null && aLastPlan.getAllMainCandidates ().isNotEmpty ())
      sMainHelp += " " +
                   EWizardText.HELP_MAIN_SCHEMATRON_CANDIDATES.getDisplayTextWithArgs (aDisplayLocale,
                                                                                       String.join (", ",
                                                                                                    aLastPlan.getAllMainCandidates ()));
    aForm.addFormGroup (new BootstrapFormGroup ().setLabel (EWizardText.LABEL_MAIN_SCHEMATRON.getDisplayText (aDisplayLocale))
                                                 .setCtrl (new HCEdit (new RequestField (PARAM_MAIN, sMain)))
                                                 .setHelpText (sMainHelp));
    aForm.addFormGroup (new BootstrapFormGroup ().setLabelMandatory (EWizardText.LABEL_FILE.getDisplayText (aDisplayLocale))
                                                 .setCtrl (new BootstrapFileUpload (PARAM_FILE, aDisplayLocale)
                                                                                                               .setCustomPlaceholder (EWizardText.PLACEHOLDER_NO_FILE.getDisplayText (aDisplayLocale)))
                                                 .setHelpText (aCurrentDraft == null ? EWizardText.HELP_FILE_SCHEMATRON
                                                                                                                       .getDisplayText (aDisplayLocale)
                                                                                     : EWizardText.HELP_FILE_KEPT.getDisplayTextWithArgs (aDisplayLocale,
                                                                                                                                          aCurrentDraft.m_sFileName,
                                                                                                                                          Integer.toString (aCurrentDraft.m_aContent.length))));
    aForm.addFormGroup (new BootstrapFormGroup ().setLabel (EWizardText.LABEL_SNAPSHOT.getDisplayText (aDisplayLocale))
                                                 .setCtrl (new HCCheckBox (new RequestFieldBoolean (PARAM_CONFIRM,
                                                                                                    false)).setValue ("true"))
                                                 .setHelpText (EWizardText.HELP_SNAPSHOT.getDisplayText (aDisplayLocale)));
    aForm.addChild (new BootstrapSubmitButton ().addChild (EWizardText.BUTTON_CHECK.getDisplayText (aDisplayLocale))
                                                .setName (PARAM_DO)
                                                .setValue (DO_CHECK));
    aForm.addChild (new BootstrapSubmitButton ().addChild (EWizardText.BUTTON_PUBLISH.getDisplayText (aDisplayLocale))
                                                .setName (PARAM_DO)
                                                .setValue (DO_PUBLISH));
    aNodeList.addChild (aForm);
  }
}
