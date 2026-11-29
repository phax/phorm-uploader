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

import org.jspecify.annotations.NonNull;

import com.helger.annotation.Nonempty;
import com.helger.base.string.StringHelper;
import com.helger.collection.commons.ICommonsList;
import com.helger.html.hc.html.forms.HCCheckBox;
import com.helger.html.hc.html.forms.HCEdit;
import com.helger.html.hc.html.grouping.HCDiv;
import com.helger.html.hc.html.textlevel.HCCode;
import com.helger.html.hc.impl.HCNodeList;
import com.helger.http.EHttpMethod;
import com.helger.phorm.uploader.config.AppSettings;
import com.helger.phorm.uploader.repo.ESchematronWizardEngine;
import com.helger.phorm.uploader.repo.ESchematronWizardMode;
import com.helger.phorm.uploader.repo.RepositoryEntry;
import com.helger.phorm.uploader.repo.SchematronWizardRequest;
import com.helger.phorm.uploader.repo.SchematronWizardService;
import com.helger.phorm.uploader.repo.VersionSuggestion;
import com.helger.phorm.uploader.repo.WizardPlan;
import com.helger.phorm.uploader.repo.WizardPrefill;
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
    super (sID, "Publish Schematron / XSLT");
  }

  @Override
  protected void fillContent (@NonNull final WebPageExecutionContext aWPEC)
  {
    final HCNodeList aNodeList = aWPEC.getNodeList ();

    final ICommonsList <RepositoryEntry> aWritable = getWritableRepositoriesOrShowError (aWPEC,
                                                                                         "a Schematron or an XSLT");
    if (aWritable == null)
      return;

    final SchematronWizardService aService = SchematronWizardService.createDefault ();
    final boolean bPost = aWPEC.getRequestScope ().getHttpMethod () == EHttpMethod.POST;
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
        aActionNodes.addChild (info ("The values were taken from the VES '" +
                                     sPrefillVes +
                                     "'. No file is copied: select the Schematron, ZIP or XSLT and choose a new version."));
      }
      else
        aActionNodes.addChild (error (aPrefill.getError ()));
    }
    else
      if (bPost && (DO_CHECK.equals (sDo) || DO_PUBLISH.equals (sDo)))
      {
        // The file: a new one replaces the one of the session
        final WizardDraft aDraft = getDraftOrShowError (aWPEC,
                                                        aActionNodes,
                                                        nMaxSize,
                                                        "an .sch, .zip, .xslt or .xsl file");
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
    final BootstrapForm aPrefillForm = getUIHandler ().createFormSelf (aWPEC);
    aPrefillForm.addChild (new HCDiv ().addChild ("Start from an existing VES of the repository (\"form prefill\"): the values of the form are taken from it; no file is copied."));
    final HCExtSelect aPrefillRepoSelect = new HCExtSelect (new RequestField (PARAM_REPO, sRepoID));
    for (final RepositoryEntry aOne : aWritable)
      aPrefillRepoSelect.addOption (aOne.getID (), aOne.getID () + " (" + aOne.getType () + ")");
    aPrefillForm.addFormGroup (new BootstrapFormGroup ().setLabel ("Repository").setCtrl (aPrefillRepoSelect));
    aPrefillForm.addFormGroup (new BootstrapFormGroup ().setLabel ("Existing VES")
                                                        .setCtrl (new HCEdit (new RequestField (PARAM_PREFILL_VES,
                                                                                                  "")))
                                                        .setHelpText ("groupID:artifactID:version - only a VES with exactly one Schematron section"));
    aPrefillForm.addChild (new BootstrapSubmitButton ().addChild ("Prefill").setName (PARAM_DO).setValue (DO_PREFILL));
    aNodeList.addChild (aPrefillForm);

    // The wizard form
    final BootstrapForm aForm = getUIHandler ().createFormSelf (aWPEC);
    aForm.setEncTypeFileUpload ();
    aForm.addChild (new HCDiv ().addChild ("Upload a Schematron (")
                                .addChild (new HCCode ().addChild (".sch"))
                                .addChild ("), a ZIP (")
                                .addChild (new HCCode ().addChild (".zip"))
                                .addChild (") with a Schematron and all the files it includes, or a single XSLT (")
                                .addChild (new HCCode ().addChild (".xslt"))
                                .addChild (" or ")
                                .addChild (new HCCode ().addChild (".xsl"))
                                .addChild ("). The VES is generated and uploaded after the file. First click 'Check' for the preview, then 'Publish'."));
    aForm.addChild (info ("The includes and abstract patterns of a ZIP are resolved in memory into one Schematron: what is stored (or transpiled) is not identical to the main file of the ZIP. An XSLT must be a single file without xsl:include and xsl:import. This is a write-once archive: nothing is ever deleted. An existing artefact can only be replaced if its version is a SNAPSHOT version (e.g. 1.0.0-SNAPSHOT). The maximum file size is " +
                          nMaxSize +
                          " bytes."));

    final HCExtSelect aRepoSelect = new HCExtSelect (new RequestField (PARAM_REPO, sRepoID));
    for (final RepositoryEntry aOne : aWritable)
      aRepoSelect.addOption (aOne.getID (), aOne.getID () + " (" + aOne.getType () + ")");
    aForm.addFormGroup (new BootstrapFormGroup ().setLabelMandatory ("Repository").setCtrl (aRepoSelect));
    aForm.addFormGroup (new BootstrapFormGroup ().setLabelMandatory ("Group ID")
                                                 .setCtrl (new HCEdit (new RequestField (PARAM_GROUP, sGroup)))
                                                 .setHelpText ("The group of the VES and of the resource"));
    aForm.addFormGroup (new BootstrapFormGroup ().setLabelMandatory ("VES artifact ID")
                                                 .setCtrl (new HCEdit (new RequestField (PARAM_ARTIFACT, sArtifact))));

    final VersionSuggestion aSuggestion = aLastPlan != null && aLastPlan.getVersionSuggestion () != null ? aLastPlan.getVersionSuggestion ()
                                                                                                         : aService.suggestVersion (sRepoID,
                                                                                                                                    sGroup,
                                                                                                                                    sArtifact);
    final String sSuggestionText = getSuggestionText (aSuggestion);
    aForm.addFormGroup (new BootstrapFormGroup ().setLabelMandatory ("VES version")
                                                 .setCtrl (new HCEdit (new RequestField (PARAM_VERSION, sVersion)))
                                                 .setHelpText ("A static version like 1.0.0 or 1.0.0-SNAPSHOT." +
                                                               (sSuggestionText == null ? ""
                                                                                        : " " + sSuggestionText)));
    aForm.addFormGroup (new BootstrapFormGroup ().setLabelMandatory ("Name")
                                                 .setCtrl (new HCEdit (new RequestField (PARAM_NAME, sName)))
                                                 .setHelpText ("The display name of the VES"));

    // What is done with the file
    final HCExtSelect aModeSelect = new HCExtSelect (new RequestField (PARAM_MODE, sModeID == null ? "" : sModeID));
    aModeSelect.addOption ("", "From the file: Schematron as is for .sch and .zip, XSLT as is for .xslt and .xsl");
    for (final ESchematronWizardMode eMode : ESchematronWizardMode.values ())
      aModeSelect.addOption (eMode.getID (), eMode.getDisplayText ());
    aForm.addFormGroup (new BootstrapFormGroup ().setLabel ("Mode")
                                                 .setCtrl (aModeSelect)
                                                 .setHelpText ("What is uploaded. Transpiling creates an XSLT from the Schematron in memory; only that XSLT is uploaded, not the Schematron."));
    final HCExtSelect aEngineSelect = new HCExtSelect (new RequestField (PARAM_ENGINE, sEngineID));
    for (final ESchematronWizardEngine eEngine : ESchematronWizardEngine.values ())
      aEngineSelect.addOption (eEngine.getID (), eEngine.getDisplayText ());
    aForm.addFormGroup (new BootstrapFormGroup ().setLabel ("Engine")
                                                 .setCtrl (aEngineSelect)
                                                 .setHelpText ("The engine of the VES (Schematron as is) or the transpiler (transpile). Not used for an XSLT. Default: SchXslt2."));

    aForm.addFormGroup (new BootstrapFormGroup ().setLabel ("Release date")
                                                 .setCtrl (new HCEdit (new RequestField (PARAM_RELEASED, sReleased)))
                                                 .setHelpText ("Optional, yyyy-MM-dd"));
    aForm.addFormGroup (new BootstrapFormGroup ().setLabel ("License SPDX ID")
                                                 .setCtrl (new HCEdit (new RequestField (PARAM_SPDX, sSpdx)))
                                                 .setHelpText ("Optional, e.g. Apache-2.0; the name is taken from the SPDX list"));
    aForm.addFormGroup (new BootstrapFormGroup ().setLabel ("License name")
                                                 .setCtrl (new HCEdit (new RequestField (PARAM_LICENSE_NAME,
                                                                                          sLicenseName)))
                                                 .setHelpText ("Optional, only needed without an SPDX ID"));
    aForm.addFormGroup (new BootstrapFormGroup ().setLabel ("Base VES")
                                                 .setCtrl (new HCEdit (new RequestField (PARAM_REQUIRES, sRequires)))
                                                 .setHelpText ("Optional: a VES of this repository that is executed first (groupID:artifactID:version). Rule sets built into phorm are not supported yet."));
    aForm.addFormGroup (new BootstrapFormGroup ().setLabel ("Resource artifact ID")
                                                 .setCtrl (new HCEdit (new RequestField (PARAM_RES_ARTIFACT,
                                                                                          sResArtifact)))
                                                 .setHelpText ("Optional, default <VES artifact ID>-sch (Schematron as is) or <VES artifact ID>-xslt"));
    aForm.addFormGroup (new BootstrapFormGroup ().setLabel ("Resource version")
                                                 .setCtrl (new HCEdit (new RequestField (PARAM_RES_VERSION,
                                                                                          sResVersion)))
                                                 .setHelpText ("Optional, default the VES version"));

    final WizardDraft aCurrentDraft = getDraft ();
    String sMainHelp = "Only for a ZIP: the path of the main Schematron inside the ZIP, the one that includes the others. Not needed if the ZIP contains exactly one Schematron.";
    if (aLastPlan != null && aLastPlan.getAllMainCandidates ().isNotEmpty ())
      sMainHelp += " Schematrons in the ZIP: " + String.join (", ", aLastPlan.getAllMainCandidates ()) + ".";
    aForm.addFormGroup (new BootstrapFormGroup ().setLabel ("Main Schematron")
                                                 .setCtrl (new HCEdit (new RequestField (PARAM_MAIN, sMain)))
                                                 .setHelpText (sMainHelp));
    aForm.addFormGroup (new BootstrapFormGroup ().setLabelMandatory ("File")
                                                 .setCtrl (new BootstrapFileUpload (PARAM_FILE,
                                                                                    aWPEC.getDisplayLocale ()).setCustomPlaceholder ("No file selected"))
                                                 .setHelpText (aCurrentDraft == null ? "An .sch, .zip, .xslt or .xsl file"
                                                                                     : "The file '" +
                                                                                       aCurrentDraft.m_sFileName +
                                                                                       "' (" +
                                                                                       aCurrentDraft.m_aContent.length +
                                                                                       " bytes) is kept for this wizard. Select a file only to replace it."));
    aForm.addFormGroup (new BootstrapFormGroup ().setLabel ("SNAPSHOT version")
                                                 .setCtrl (new HCCheckBox (new RequestFieldBoolean (PARAM_CONFIRM,
                                                                                                     false)).setValue ("true"))
                                                 .setHelpText ("Tick to confirm that existing artefacts with a SNAPSHOT version are replaced (needed for SNAPSHOT versions only)"));
    aForm.addChild (new BootstrapSubmitButton ().addChild ("Check").setName (PARAM_DO).setValue (DO_CHECK));
    aForm.addChild (new BootstrapSubmitButton ().addChild ("Publish").setName (PARAM_DO).setValue (DO_PUBLISH));
    aNodeList.addChild (aForm);
  }
}
