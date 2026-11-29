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
import org.jspecify.annotations.Nullable;

import com.helger.annotation.Nonempty;
import com.helger.base.string.StringHelper;
import com.helger.collection.commons.ICommonsList;
import com.helger.html.hc.html.forms.HCCheckBox;
import com.helger.html.hc.html.forms.HCEdit;
import com.helger.html.hc.html.grouping.HCDiv;
import com.helger.html.hc.html.grouping.HCPre;
import com.helger.html.hc.html.grouping.HCUL;
import com.helger.html.hc.html.tabular.HCCol;
import com.helger.html.hc.html.textlevel.HCCode;
import com.helger.html.hc.impl.HCNodeList;
import com.helger.http.EHttpMethod;
import com.helger.phorm.uploader.config.AppSettings;
import com.helger.phorm.uploader.config.CApp;
import com.helger.phorm.uploader.repo.ERepositoryAccess;
import com.helger.phorm.uploader.repo.RepositoryEntry;
import com.helger.phorm.uploader.repo.RepositoryLoadResult;
import com.helger.phorm.uploader.repo.RepositoryRegistry;
import com.helger.phorm.uploader.repo.VersionSuggestion;
import com.helger.phorm.uploader.repo.XsdWizardPlan;
import com.helger.phorm.uploader.repo.XsdWizardPlanItem;
import com.helger.phorm.uploader.repo.XsdWizardPrefill;
import com.helger.phorm.uploader.repo.XsdWizardRequest;
import com.helger.phorm.uploader.repo.XsdWizardResult;
import com.helger.phorm.uploader.repo.XsdWizardService;
import com.helger.phorm.uploader.repo.XsdWizardStepResult;
import com.helger.phorm.uploader.ui.AbstractAppWebPage;
import com.helger.photon.bootstrap5.button.BootstrapSubmitButton;
import com.helger.photon.bootstrap5.form.BootstrapForm;
import com.helger.photon.bootstrap5.form.BootstrapFormGroup;
import com.helger.photon.bootstrap5.table.BootstrapTable;
import com.helger.photon.bootstrap5.uictrls.ext.BootstrapFileUpload;
import com.helger.photon.core.form.RequestField;
import com.helger.photon.core.form.RequestFieldBoolean;
import com.helger.photon.security.login.LoggedInUserManager;
import com.helger.photon.security.util.SecurityHelper;
import com.helger.photon.uicore.html.select.HCExtSelect;
import com.helger.photon.uicore.page.WebPageExecutionContext;
import com.helger.web.fileupload.IFileItem;
import com.helger.web.scope.ISessionWebScope;
import com.helger.web.scope.mgr.WebScopeManager;

/**
 * The wizard "Publish XSD": upload an XML Schema (or a ZIP with the XML Schema and everything it
 * includes or imports) and get the VES generated and uploaded in the background.
 * <ol>
 * <li><b>Input</b>: repository, VES coordinate, name, optional values and the file. The form can be
 * prefilled from an existing VES of the repository.</li>
 * <li><b>Check</b>: pre-flight validation and a preview of everything that would be written (a dry
 * run). Nothing is written. The uploaded file is kept in the session (one file per session, at
 * most the upload limit), so that it is not selected again for the next step.</li>
 * <li><b>Publish</b>: only accepted for the input that was checked successfully. The checks run
 * again under the write lock of the repository, the resource is written first and the VES last.
 * A SNAPSHOT overwrite needs a confirmation.</li>
 * </ol>
 *
 * @author Philip Helger
 */
public final class PageSecureXsdWizard extends AbstractAppWebPage
{
  private static final String PARAM_REPO = "repo";
  private static final String PARAM_GROUP = "group";
  private static final String PARAM_ARTIFACT = "artifact";
  private static final String PARAM_VERSION = "version";
  private static final String PARAM_NAME = "name";
  private static final String PARAM_RELEASED = "released";
  private static final String PARAM_SPDX = "spdx";
  private static final String PARAM_LICENSE_NAME = "licensename";
  private static final String PARAM_REQUIRES = "requires";
  private static final String PARAM_RES_ARTIFACT = "resartifact";
  private static final String PARAM_RES_VERSION = "resversion";
  private static final String PARAM_MAIN = "main";
  private static final String PARAM_FILE = "file";
  private static final String PARAM_CONFIRM = "confirm";
  private static final String PARAM_PREFILL_VES = "prefillves";
  /** The name of the submit buttons */
  private static final String PARAM_DO = "do";
  private static final String DO_CHECK = "check";
  private static final String DO_PUBLISH = "publish";
  private static final String DO_PREFILL = "prefill";

  private static final String SESSION_ATTR_DRAFT = PageSecureXsdWizard.class.getName () + ".draft";

  /**
   * The file of the wizard that is kept in the session, and the fingerprint of the input that was
   * checked successfully last.
   */
  private static final class WizardDraft
  {
    private final String m_sUserID;
    private final String m_sFileName;
    private final byte [] m_aContent;
    private String m_sCheckedFingerprint;

    WizardDraft (@Nullable final String sUserID, @NonNull final String sFileName, @NonNull final byte [] aContent)
    {
      m_sUserID = sUserID;
      m_sFileName = sFileName;
      m_aContent = aContent;
    }
  }

  public PageSecureXsdWizard (@NonNull @Nonempty final String sID)
  {
    super (sID, "Publish XSD");
  }

  @Nullable
  private static String _getCurrentUserID ()
  {
    return LoggedInUserManager.getInstance ().getCurrentUserID ();
  }

  @Nullable
  private static WizardDraft _getDraft ()
  {
    final ISessionWebScope aSessionScope = WebScopeManager.getSessionScope (false);
    if (aSessionScope != null && aSessionScope.attrs ().getValue (SESSION_ATTR_DRAFT) instanceof final WizardDraft aDraft)
    {
      // Never use the file of somebody else
      if (StringHelper.isEmpty (aDraft.m_sUserID) || aDraft.m_sUserID.equals (_getCurrentUserID ()))
        return aDraft;
    }
    return null;
  }

  private static void _setDraft (@NonNull final WizardDraft aDraft)
  {
    WebScopeManager.getSessionScope (true).attrs ().putIn (SESSION_ATTR_DRAFT, aDraft);
  }

  private static void _clearDraft ()
  {
    final ISessionWebScope aSessionScope = WebScopeManager.getSessionScope (false);
    if (aSessionScope != null)
      aSessionScope.attrs ().remove (SESSION_ATTR_DRAFT);
  }

  @NonNull
  private static HCUL _list (@NonNull final ICommonsList <String> aTexts)
  {
    final HCUL ret = new HCUL ();
    for (final String sText : aTexts)
      ret.addItem (sText);
    return ret;
  }

  private void _showPlan (@NonNull final HCNodeList aNodeList, @NonNull final XsdWizardPlan aPlan)
  {
    if (aPlan.getAllErrors ().isNotEmpty ())
      aNodeList.addChild (error (new HCDiv ().addChild ("The checks found problems - nothing can be written:")
                                             .addChild (_list (aPlan.getAllErrors ()))));
    if (aPlan.getAllWarnings ().isNotEmpty ())
      aNodeList.addChild (warn (new HCDiv ().addChild ("Warnings:").addChild (_list (aPlan.getAllWarnings ()))));
    if (aPlan.getAllInfos ().isNotEmpty ())
      aNodeList.addChild (info (_list (aPlan.getAllInfos ())));

    if (aPlan.getAllItems ().isNotEmpty ())
    {
      final BootstrapTable aTable = new BootstrapTable (HCCol.star (),
                                                        HCCol.star (),
                                                        HCCol.star (),
                                                        HCCol.star (),
                                                        HCCol.star ());
      aTable.addHeaderRow ().addCells ("Step", "Artefact", "Size", "SHA-256", "State");
      int nStep = 0;
      for (final XsdWizardPlanItem aItem : aPlan.getAllItems ())
      {
        ++nStep;
        aTable.addBodyRow ()
              .addCells (nStep + (aItem.isVES () ? " (last): VES" : ": resource"),
                         aItem.getCoordinate () + " " + aItem.getFileExt (),
                         Long.toString (aItem.getSize ()) + " bytes",
                         aItem.getSha256 (),
                         aItem.getState ().getDisplayText ());
      }
      aNodeList.addChild (new HCDiv ().addChild ("What would be written - the resource first, the VES last:"));
      aNodeList.addChild (aTable);
    }
    if (aPlan.getVesXml () != null)
    {
      aNodeList.addChild (new HCDiv ().addChild ("The generated VES:"));
      aNodeList.addChild (new HCPre ().addChild (aPlan.getVesXml ()));
    }
    if (aPlan.isOK ())
    {
      if (aPlan.isNothingToDo ())
        aNodeList.addChild (success ("Everything is already present with identical content - there is nothing to publish."));
      else
        if (aPlan.isOverwriteConfirmationNeeded ())
          aNodeList.addChild (warn ("An existing SNAPSHOT artefact would be replaced. Tick the confirmation to publish."));
        else
          aNodeList.addChild (success ("All checks passed. Nothing was written yet - click 'Publish' to write the files."));
    }
  }

  private void _showResult (@NonNull final HCNodeList aNodeList, @NonNull final XsdWizardResult aResult)
  {
    final HCDiv aBox = new HCDiv ().addChild (aResult.getOutcome ().getDisplayText () + ": " + aResult.getMessage ());
    if (aResult.getAllSteps ().isNotEmpty ())
    {
      final BootstrapTable aTable = new BootstrapTable (HCCol.star (), HCCol.star (), HCCol.star ());
      aTable.addHeaderRow ().addCells ("Artefact", "Result", "Details");
      for (final XsdWizardStepResult aStep : aResult.getAllSteps ())
        aTable.addBodyRow ()
              .addCells (aStep.getItem ().getCoordinate () + " " + aStep.getItem ().getFileExt (),
                         aStep.getState ().getDisplayText (),
                         aStep.getMessage () == null ? "" : aStep.getMessage ());
      aBox.addChild (aTable);
    }
    if (aResult.getOutcome ().isSuccess ())
    {
      aNodeList.addChild (success (aBox));
      aNodeList.addChild (info ("phorm only sees the new VES after it reloaded its repositories."));
    }
    else
    {
      aNodeList.addChild (error (aBox));
      if (aResult.getPlan ().getAllErrors ().isNotEmpty ())
        aNodeList.addChild (error (new HCDiv ().addChild ("Problems:").addChild (_list (aResult.getPlan ().getAllErrors ()))));
    }
  }

  @Nullable
  private static String _getSuggestionText (@Nullable final VersionSuggestion aSuggestion)
  {
    if (aSuggestion == null)
      return null;
    if (aSuggestion.getBase () == null)
      return "No release version of this VES exists yet - suggestion: " + aSuggestion.getNextMajor ();
    return "Highest release version: " +
           aSuggestion.getBase () +
           " - next micro: " +
           aSuggestion.getNextMicro () +
           ", next minor: " +
           aSuggestion.getNextMinor () +
           ", next major: " +
           aSuggestion.getNextMajor () +
           " (a SNAPSHOT version is never the base)";
  }

  @Override
  protected void fillContent (@NonNull final WebPageExecutionContext aWPEC)
  {
    final HCNodeList aNodeList = aWPEC.getNodeList ();

    // Also checked here, in addition to the display filter of the menu item
    if (!SecurityHelper.hasCurrentUserRole (CApp.ROLE_UPLOADER_ID))
    {
      aNodeList.addChild (error ("You need the role 'uploader' to publish an XSD."));
      return;
    }

    final RepositoryLoadResult aLoadResult = RepositoryRegistry.getInstance ().getLoadResult ();
    final ICommonsList <RepositoryEntry> aWritable = aLoadResult.getAllEntries ()
                                                                .getAll (x -> x.isOpen () &&
                                                                              x.getWritable () != ERepositoryAccess.NO);
    if (aWritable.isEmpty ())
    {
      aNodeList.addChild (warn ("No writable repository is available. A repository must be configured with writable=\"true\" - see the page 'Repositories'."));
      return;
    }

    final XsdWizardService aService = XsdWizardService.createDefault ();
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
    String sMain = aWPEC.params ().getAsStringTrimmed (PARAM_MAIN);

    // Result of the actions
    final HCNodeList aActionNodes = new HCNodeList ();
    XsdWizardPlan aLastPlan = null;

    if (DO_PREFILL.equals (sDo))
    {
      final String sPrefillVes = aWPEC.params ().getAsStringTrimmed (PARAM_PREFILL_VES);
      final XsdWizardPrefill aPrefill = aService.loadPrefill (sRepoID, sPrefillVes);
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
        aActionNodes.addChild (info ("The values were taken from the VES '" +
                                     sPrefillVes +
                                     "'. No file is copied: select the XSD or ZIP and choose a new version."));
      }
      else
        aActionNodes.addChild (error (aPrefill.getError ()));
    }
    else
      if (bPost && (DO_CHECK.equals (sDo) || DO_PUBLISH.equals (sDo)))
      {
        // The file: a new one replaces the one of the session
        WizardDraft aDraft = _getDraft ();
        final IFileItem aFile = aWPEC.params ().getAsFileItem (PARAM_FILE);
        boolean bFileOK = true;
        if (aFile != null && StringHelper.isNotEmpty (aFile.getNameSecure ()))
        {
          if (aFile.getSize () > nMaxSize)
          {
            aActionNodes.addChild (error ("The file has " +
                                          aFile.getSize () +
                                          " bytes but at most " +
                                          nMaxSize +
                                          " bytes are allowed."));
            bFileOK = false;
          }
          else
          {
            final byte [] aBytes = aFile.directGet ();
            if (aBytes == null)
            {
              aActionNodes.addChild (error ("The file could not be read."));
              bFileOK = false;
            }
            else
            {
              aDraft = new WizardDraft (_getCurrentUserID (), aFile.getNameSecure (), aBytes);
              _setDraft (aDraft);
            }
          }
        }

        if (bFileOK)
        {
          if (aDraft == null)
            aActionNodes.addChild (error ("No file was received. Select an .xsd or .zip file - it may also be larger than the allowed " +
                                          nMaxSize +
                                          " bytes."));
          else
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
            if (DO_CHECK.equals (sDo))
            {
              aLastPlan = aService.plan (aRequest);
              aDraft.m_sCheckedFingerprint = aLastPlan.isOK () ? aRequest.getFingerprint () : null;
              _showPlan (aActionNodes, aLastPlan);
            }
            else
            {
              // Publish: only what was checked
              if (!aRequest.getFingerprint ().equals (aDraft.m_sCheckedFingerprint))
                aActionNodes.addChild (error ("The input was not checked successfully in this form (or it changed since). Click 'Check' first, look at the preview, then publish."));
              else
              {
                final XsdWizardResult aResult = aService.commit (aRequest,
                                                                 aWPEC.params ().isCheckBoxChecked (PARAM_CONFIRM,
                                                                                                    false));
                _showResult (aActionNodes, aResult);
                aLastPlan = aResult.getPlan ();
                if (aResult.getOutcome ().isSuccess ())
                {
                  _clearDraft ();
                  aDraft = null;
                }
                else
                {
                  // Another check is needed before the next attempt
                  aDraft.m_sCheckedFingerprint = null;
                }
              }
            }
          }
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
                                                        .setHelpText ("groupID:artifactID:version - only a VES with an XSD"));
    aPrefillForm.addChild (new BootstrapSubmitButton ().addChild ("Prefill").setName (PARAM_DO).setValue (DO_PREFILL));
    aNodeList.addChild (aPrefillForm);

    // The wizard form
    final BootstrapForm aForm = getUIHandler ().createFormSelf (aWPEC);
    aForm.setEncTypeFileUpload ();
    aForm.addChild (new HCDiv ().addChild ("Upload an XML Schema (")
                                .addChild (new HCCode ().addChild (".xsd"))
                                .addChild (") or a ZIP (")
                                .addChild (new HCCode ().addChild (".zip"))
                                .addChild (") with the XML Schema and all XML Schemas it includes or imports. The VES is generated and uploaded after the file. First click 'Check' for the preview, then 'Publish'."));
    aForm.addChild (info ("This is a write-once archive: nothing is ever deleted. An existing artefact can only be replaced if its version is a SNAPSHOT version (e.g. 1.0.0-SNAPSHOT). The maximum file size is " +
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
    final String sSuggestionText = _getSuggestionText (aSuggestion);
    aForm.addFormGroup (new BootstrapFormGroup ().setLabelMandatory ("VES version")
                                                 .setCtrl (new HCEdit (new RequestField (PARAM_VERSION, sVersion)))
                                                 .setHelpText ("A static version like 1.0.0 or 1.0.0-SNAPSHOT." +
                                                               (sSuggestionText == null ? ""
                                                                                        : " " + sSuggestionText)));
    aForm.addFormGroup (new BootstrapFormGroup ().setLabelMandatory ("Name")
                                                 .setCtrl (new HCEdit (new RequestField (PARAM_NAME, sName)))
                                                 .setHelpText ("The display name of the VES"));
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
                                                 .setHelpText ("Optional, default <VES artifact ID>-xsd"));
    aForm.addFormGroup (new BootstrapFormGroup ().setLabel ("Resource version")
                                                 .setCtrl (new HCEdit (new RequestField (PARAM_RES_VERSION,
                                                                                          sResVersion)))
                                                 .setHelpText ("Optional, default the VES version"));

    final WizardDraft aCurrentDraft = _getDraft ();
    String sMainHelp = "Only for a ZIP: the path of the main XML Schema inside the ZIP, the one that includes or imports the others. Not needed if the ZIP contains exactly one XML Schema.";
    if (aLastPlan != null && aLastPlan.getAllXsdEntries ().isNotEmpty ())
      sMainHelp += " XML Schemas in the ZIP: " + String.join (", ", aLastPlan.getAllXsdEntries ()) + ".";
    aForm.addFormGroup (new BootstrapFormGroup ().setLabel ("Main XML Schema")
                                                 .setCtrl (new HCEdit (new RequestField (PARAM_MAIN, sMain)))
                                                 .setHelpText (sMainHelp));
    aForm.addFormGroup (new BootstrapFormGroup ().setLabelMandatory ("File")
                                                 .setCtrl (new BootstrapFileUpload (PARAM_FILE,
                                                                                    aWPEC.getDisplayLocale ()).setCustomPlaceholder ("No file selected"))
                                                 .setHelpText (aCurrentDraft == null ? "An .xsd or a .zip file"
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
