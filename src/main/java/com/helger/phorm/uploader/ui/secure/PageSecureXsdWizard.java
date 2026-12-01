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
import com.helger.phorm.uploader.repo.RepositoryEntry;
import com.helger.phorm.uploader.repo.VersionSuggestion;
import com.helger.phorm.uploader.repo.WizardPlan;
import com.helger.phorm.uploader.repo.WizardPrefill;
import com.helger.phorm.uploader.repo.XsdWizardRequest;
import com.helger.phorm.uploader.repo.XsdWizardService;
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
 * The wizard "Publish XSD": upload an XML Schema (or a ZIP with the XML Schema and everything it
 * includes or imports) and get the VES generated and uploaded in the background.
 * <ol>
 * <li><b>Input</b>: repository, VES coordinate, name, optional values and the file. The form can be
 * prefilled from an existing VES of the repository.</li>
 * <li><b>Check</b>: pre-flight validation and a preview of everything that would be written (a dry
 * run). Nothing is written. The uploaded file is kept in the session (one file per session, at most
 * the upload limit), so that it is not selected again for the next step.</li>
 * <li><b>Publish</b>: only accepted for the input that was checked successfully. The checks run
 * again under the write lock of the repository, the resource is written first and the VES last. A
 * SNAPSHOT overwrite needs a confirmation.</li>
 * </ol>
 *
 * @author Philip Helger
 */
public final class PageSecureXsdWizard extends AbstractPageSecureWizard
{
  public PageSecureXsdWizard (@NonNull @Nonempty final String sID)
  {
    super (sID, EWizardText.PAGE_NAME_XSD);
  }

  @Override
  protected void fillContent (@NonNull final WebPageExecutionContext aWPEC)
  {
    final HCNodeList aNodeList = aWPEC.getNodeList ();
    final Locale aDisplayLocale = aWPEC.getDisplayLocale ();

    final ICommonsList <RepositoryEntry> aWritable = getWritableRepositoriesOrShowError (aWPEC,
                                                                                         EWizardText.ERR_ROLE_XSD);
    if (aWritable == null)
      return;

    final XsdWizardService aService = XsdWizardService.createDefault ();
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
    String sMain = aWPEC.params ().getAsStringTrimmed (PARAM_MAIN);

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
        sMain = aPrefill.getMain ();
        aActionNodes.addChild (info (EWizardText.INFO_PREFILLED_XSD.getDisplayTextWithArgs (aDisplayLocale,
                                                                                            sPrefillVes)));
      }
      else
        aActionNodes.addChild (error (aPrefill.getError (aDisplayLocale)));
    }
    else
      if (bPost && (DO_CHECK.equals (sDo) || DO_PUBLISH.equals (sDo)))
      {
        // The file: a new one replaces the one of the session
        final WizardDraft aDraft = getDraftOrShowError (aWPEC, aActionNodes, nMaxSize, EWizardText.FILE_KINDS_XSD);
        if (aDraft != null)
        {
          final XsdWizardRequest aRequest = new XsdWizardRequest (sRepoID,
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
                                                        .setHelpText (EWizardText.HELP_PREFILL_XSD.getDisplayText (aDisplayLocale)));
    aPrefillForm.addChild (new BootstrapSubmitButton ().addChild (EWizardText.BUTTON_PREFILL.getDisplayText (aDisplayLocale))
                                                       .setName (PARAM_DO)
                                                       .setValue (DO_PREFILL));
    aNodeList.addChild (aPrefillForm);

    // The wizard form
    final BootstrapForm aForm = createFormSelfWithNonce (aWPEC);
    aForm.setEncTypeFileUpload ();
    aForm.addChild (new HCDiv ().addChild (EWizardText.INTRO_XSD_1.getDisplayText (aDisplayLocale))
                                .addChild (new HCCode ().addChild (".xsd"))
                                .addChild (EWizardText.INTRO_XSD_2.getDisplayText (aDisplayLocale))
                                .addChild (new HCCode ().addChild (".zip"))
                                .addChild (EWizardText.INTRO_XSD_3.getDisplayText (aDisplayLocale)));
    aForm.addChild (info (EWizardText.INFO_XSD.getDisplayTextWithArgs (aDisplayLocale, Long.toString (nMaxSize))));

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
                                                 .setHelpText (EWizardText.HELP_RES_ARTIFACT_ID_XSD.getDisplayText (aDisplayLocale)));
    aForm.addFormGroup (new BootstrapFormGroup ().setLabel (EWizardText.LABEL_RES_VERSION.getDisplayText (aDisplayLocale))
                                                 .setCtrl (new HCEdit (new RequestField (PARAM_RES_VERSION,
                                                                                         sResVersion)))
                                                 .setHelpText (EWizardText.HELP_RES_VERSION.getDisplayText (aDisplayLocale)));

    final WizardDraft aCurrentDraft = getDraft ();
    String sMainHelp = EWizardText.HELP_MAIN_XSD.getDisplayText (aDisplayLocale);
    if (aLastPlan != null && aLastPlan.getAllMainCandidates ().isNotEmpty ())
      sMainHelp += " " +
                   EWizardText.HELP_MAIN_XSD_CANDIDATES.getDisplayTextWithArgs (aDisplayLocale,
                                                                                String.join (", ",
                                                                                             aLastPlan.getAllMainCandidates ()));
    aForm.addFormGroup (new BootstrapFormGroup ().setLabel (EWizardText.LABEL_MAIN_XSD.getDisplayText (aDisplayLocale))
                                                 .setCtrl (new HCEdit (new RequestField (PARAM_MAIN, sMain)))
                                                 .setHelpText (sMainHelp));
    aForm.addFormGroup (new BootstrapFormGroup ().setLabelMandatory (EWizardText.LABEL_FILE.getDisplayText (aDisplayLocale))
                                                 .setCtrl (new BootstrapFileUpload (PARAM_FILE, aDisplayLocale)
                                                                                                               .setCustomPlaceholder (EWizardText.PLACEHOLDER_NO_FILE.getDisplayText (aDisplayLocale)))
                                                 .setHelpText (aCurrentDraft == null ? EWizardText.HELP_FILE_XSD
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
