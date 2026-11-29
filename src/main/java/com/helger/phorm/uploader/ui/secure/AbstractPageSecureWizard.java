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

import java.util.function.Function;
import java.util.function.Supplier;

import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

import com.helger.annotation.Nonempty;
import com.helger.base.string.StringHelper;
import com.helger.collection.commons.ICommonsList;
import com.helger.html.hc.html.forms.HCDataList;
import com.helger.html.hc.html.forms.HCEdit;
import com.helger.html.hc.html.forms.HCOption;
import com.helger.html.hc.html.grouping.HCDiv;
import com.helger.html.hc.html.grouping.HCPre;
import com.helger.html.hc.html.grouping.HCUL;
import com.helger.html.hc.html.tabular.HCCol;
import com.helger.html.hc.impl.HCNodeList;
import com.helger.phorm.client.PhormVESID;
import com.helger.phorm.uploader.config.CApp;
import com.helger.phorm.uploader.phorm.PhormService;
import com.helger.phorm.uploader.phorm.PhormVESIDList;
import com.helger.phorm.uploader.repo.BaseVESCandidates;
import com.helger.phorm.uploader.repo.RepositoryAccessException;
import com.helger.phorm.uploader.repo.ERepositoryAccess;
import com.helger.phorm.uploader.repo.RepositoryEntry;
import com.helger.phorm.uploader.repo.RepositoryRegistry;
import com.helger.phorm.uploader.repo.VersionSuggestion;
import com.helger.phorm.uploader.repo.WizardPlan;
import com.helger.phorm.uploader.repo.WizardPlanItem;
import com.helger.phorm.uploader.repo.WizardResult;
import com.helger.phorm.uploader.repo.WizardStepResult;
import com.helger.phorm.uploader.ui.AbstractAppWebPage;
import com.helger.photon.bootstrap5.form.BootstrapFormGroup;
import com.helger.photon.core.form.RequestField;
import com.helger.photon.bootstrap5.table.BootstrapTable;
import com.helger.photon.security.login.LoggedInUserManager;
import com.helger.photon.security.util.SecurityHelper;
import com.helger.photon.uicore.page.WebPageExecutionContext;
import com.helger.web.fileupload.IFileItem;
import com.helger.web.scope.ISessionWebScope;
import com.helger.web.scope.mgr.WebScopeManager;
import com.helger.xml.microdom.MicroQName;

/**
 * The shared parts of the publishing wizards (XSD and Schematron/XSLT): the file that is kept in the
 * session between the check and the publish, the display of the check and of the result, and the
 * selection of the writable repositories.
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

  protected AbstractPageSecureWizard (@NonNull @Nonempty final String sID, @NonNull final String sName)
  {
    super (sID, sName);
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
    if (aSessionScope != null && aSessionScope.attrs ().getValue (_getSessionAttrName ()) instanceof final WizardDraft aDraft)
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
   * @return The writable repositories, <code>null</code> if the wizard cannot be shown (the reason
   *         was added to the node list).
   */
  @Nullable
  protected final ICommonsList <RepositoryEntry> getWritableRepositoriesOrShowError (@NonNull final WebPageExecutionContext aWPEC,
                                                                                       @NonNull final String sWhat)
  {
    final HCNodeList aNodeList = aWPEC.getNodeList ();

    // Also checked here, in addition to the display filter of the menu item
    if (!SecurityHelper.hasCurrentUserRole (CApp.ROLE_UPLOADER_ID))
    {
      aNodeList.addChild (error ("You need the role 'uploader' to publish " + sWhat + "."));
      return null;
    }

    final ICommonsList <RepositoryEntry> aWritable = RepositoryRegistry.getInstance ()
                                                                       .getLoadResult ()
                                                                       .getAllEntries ()
                                                                       .getAll (x -> x.isOpen () &&
                                                                                     x.getWritable () != ERepositoryAccess.NO);
    if (aWritable.isEmpty ())
    {
      aNodeList.addChild (warn ("No writable repository is available. A repository must be configured with writable=\"true\" - see the page 'Repositories'."));
      return null;
    }
    return aWritable;
  }

  protected final void showPlan (@NonNull final HCNodeList aNodeList, @NonNull final WizardPlan aPlan)
  {
    if (aPlan.getAllErrors ().isNotEmpty ())
      aNodeList.addChild (error (new HCDiv ().addChild ("The checks found problems - nothing can be written:")
                                             .addChild (list (aPlan.getAllErrors ()))));
    if (aPlan.getAllWarnings ().isNotEmpty ())
      aNodeList.addChild (warn (new HCDiv ().addChild ("Warnings:").addChild (list (aPlan.getAllWarnings ()))));
    if (aPlan.getAllInfos ().isNotEmpty ())
      aNodeList.addChild (info (list (aPlan.getAllInfos ())));

    if (aPlan.getAllItems ().isNotEmpty ())
    {
      final BootstrapTable aTable = new BootstrapTable (HCCol.star (),
                                                        HCCol.star (),
                                                        HCCol.star (),
                                                        HCCol.star (),
                                                        HCCol.star ());
      aTable.addHeaderRow ().addCells ("Step", "Artefact", "Size", "SHA-256", "State");
      int nStep = 0;
      for (final WizardPlanItem aItem : aPlan.getAllItems ())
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

  protected final void showResult (@NonNull final WebPageExecutionContext aWPEC,
                                   @NonNull final HCNodeList aNodeList,
                                   @NonNull final WizardResult aResult)
  {
    final HCDiv aBox = new HCDiv ().addChild (aResult.getOutcome ().getDisplayText () + ": " + aResult.getMessage ());
    if (aResult.getAllSteps ().isNotEmpty ())
    {
      final BootstrapTable aTable = new BootstrapTable (HCCol.star (), HCCol.star (), HCCol.star ());
      aTable.addHeaderRow ().addCells ("Artefact", "Result", "Details");
      for (final WizardStepResult aStep : aResult.getAllSteps ())
        aTable.addBodyRow ()
              .addCells (aStep.getItem ().getCoordinate () + " " + aStep.getItem ().getFileExt (),
                         aStep.getState ().getDisplayText (),
                         aStep.getMessage () == null ? "" : aStep.getMessage ());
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
        aNodeList.addChild (error (new HCDiv ().addChild ("Problems:").addChild (list (aResult.getPlan ().getAllErrors ()))));
    }
  }

  /**
   * Get the file of the wizard: a newly selected file replaces the one of the session, else the
   * one of the session is used.
   *
   * @param aWPEC
   *        The context. May not be <code>null</code>.
   * @param aActionNodes
   *        The node list that receives the errors. May not be <code>null</code>.
   * @param nMaxSize
   *        The maximum size of the file in bytes.
   * @param sFileKinds
   *        The text for the error message if there is no file, e.g. <code>an .xsd or .zip
   *        file</code>. May not be <code>null</code>.
   * @return <code>null</code> if there is no usable file (the error was added to the node list).
   */
  @Nullable
  protected final WizardDraft getDraftOrShowError (@NonNull final WebPageExecutionContext aWPEC,
                                                   @NonNull final HCNodeList aActionNodes,
                                                   final long nMaxSize,
                                                   @NonNull final String sFileKinds)
  {
    WizardDraft aDraft = getDraft ();
    final IFileItem aFile = aWPEC.params ().getAsFileItem (PARAM_FILE);
    if (aFile != null && StringHelper.isNotEmpty (aFile.getNameSecure ()))
    {
      if (aFile.getSize () > nMaxSize)
      {
        aActionNodes.addChild (error ("The file has " +
                                      aFile.getSize () +
                                      " bytes but at most " +
                                      nMaxSize +
                                      " bytes are allowed."));
        return null;
      }
      final byte [] aBytes = aFile.directGet ();
      if (aBytes == null)
      {
        aActionNodes.addChild (error ("The file could not be read."));
        return null;
      }
      aDraft = new WizardDraft (getCurrentUserID (), aFile.getNameSecure (), aBytes);
      setDraft (aDraft);
    }

    if (aDraft == null)
      aActionNodes.addChild (error ("No file was received. Select " +
                                    sFileKinds +
                                    " - it may also be larger than the allowed " +
                                    nMaxSize +
                                    " bytes."));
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
      showPlan (aActionNodes, aPlan);
      return aPlan;
    }

    // Publish: only what was checked
    if (!sFingerprint.equals (aDraft.m_sCheckedFingerprint))
    {
      aActionNodes.addChild (error ("The input was not checked successfully in this form (or it changed since). Click 'Check' first, look at the preview, then publish."));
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
   * Create the form group of the base VES. The text field offers the VES of the selected repository
   * and the rule sets built into phorm (if phorm is connected) as suggestions; any other value can
   * still be typed.
   *
   * @param sRequires
   *        The current value. May be <code>null</code>.
   * @param sRepoID
   *        The ID of the selected repository. May be <code>null</code>.
   * @return The form group. Never <code>null</code>.
   */
  @NonNull
  protected static final BootstrapFormGroup createBaseVESFormGroup (@Nullable final String sRequires,
                                                                    @Nullable final String sRepoID)
  {
    final HCDataList aDataList = new HCDataList ();
    aDataList.setID ("requires-suggestions");
    int nSuggestions = 0;

    // VES of the same repository
    if (StringHelper.isNotEmpty (sRepoID))
    {
      try
      {
        for (final String sVESID : RepositoryRegistry.getInstance ()
                                                     .withReadAccess (sRepoID, BaseVESCandidates::getVESIDs))
        {
          aDataList.addChild (new HCOption ().setValue (sVESID).setLabel ("this repository"));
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
    String sHelp = "Optional: a VES that is executed first (groupID:artifactID:version).";
    if (aPhorm.isConfigured ())
    {
      final PhormVESIDList aList = aPhorm.getVESIDs ();
      if (aList.isAvailable ())
      {
        for (final PhormVESID aVESID : aList.getAllBuiltIn ())
          if (!aVESID.isDeprecated ())
          {
            aDataList.addChild (new HCOption ().setValue (aVESID.getVESID ().getAsSingleID ())
                                               .setLabel ("built into phorm"));
            ++nSuggestions;
          }
        sHelp += " A VES of this repository or a rule set built into phorm.";
      }
      else
        sHelp += " A VES of this repository. The rule sets built into phorm are not available right now: " +
                 aList.getMessage ();
    }
    else
      sHelp += " A VES of this repository. Rule sets built into phorm need the configuration property 'phorm.uploader.phorm.url'.";
    if (nSuggestions > 0)
      sHelp += " Start typing to see the suggestions.";

    final HCEdit aEdit = new HCEdit (new RequestField (PARAM_REQUIRES, sRequires));
    aEdit.customAttrs ().put (new MicroQName ("list"), "requires-suggestions");
    return new BootstrapFormGroup ().setLabel ("Base VES")
                                    .setCtrl (new HCNodeList ().addChild (aEdit).addChild (aDataList))
                                    .setHelpText (sHelp);
  }

  @Nullable
  protected static final String getSuggestionText (@Nullable final VersionSuggestion aSuggestion)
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
}
