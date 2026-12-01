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

import java.io.IOException;
import java.util.Locale;

import org.jspecify.annotations.NonNull;

import com.helger.annotation.Nonempty;
import com.helger.base.string.StringHelper;
import com.helger.collection.commons.ICommonsList;
import com.helger.diver.api.coord.DVRCoordinate;
import com.helger.html.hc.html.forms.HCCheckBox;
import com.helger.html.hc.html.forms.HCEdit;
import com.helger.html.hc.html.grouping.HCDiv;
import com.helger.html.hc.html.grouping.HCUL;
import com.helger.html.hc.html.textlevel.HCCode;
import com.helger.html.hc.impl.HCNodeList;
import com.helger.phorm.uploader.config.CApp;
import com.helger.phorm.uploader.repo.ERepositoryAccess;
import com.helger.phorm.uploader.repo.RepositoryEntry;
import com.helger.phorm.uploader.repo.RepositoryLoadResult;
import com.helger.phorm.uploader.repo.RepositoryRegistry;
import com.helger.phorm.uploader.repo.UploadHelper;
import com.helger.phorm.uploader.repo.UploadRequest;
import com.helger.phorm.uploader.repo.EUploadOutcome;
import com.helger.phorm.uploader.repo.UploadResult;
import com.helger.phorm.uploader.repo.UploadService;
import com.helger.phorm.uploader.repo.WormPolicy;
import com.helger.phorm.uploader.text.EUploadText;
import com.helger.phorm.uploader.ui.AbstractAppWebPage;
import com.helger.photon.bootstrap5.button.BootstrapSubmitButton;
import com.helger.photon.bootstrap5.form.BootstrapForm;
import com.helger.photon.bootstrap5.form.BootstrapFormGroup;
import com.helger.photon.bootstrap5.uictrls.ext.BootstrapFileUpload;
import com.helger.photon.core.form.RequestField;
import com.helger.photon.core.form.RequestFieldBoolean;
import com.helger.photon.security.util.SecurityHelper;
import com.helger.photon.uicore.html.select.HCExtSelect;
import com.helger.photon.uicore.page.WebPageExecutionContext;
import com.helger.web.fileupload.IFileItem;

/**
 * Upload a single file to a repository, or check it without uploading (like
 * <code>scuba upload</code> with and without <code>--dry-run</code>). The overwrite of an existing
 * artefact is not an option of the user: it is derived from the WORM policy of the archive, see
 * {@link WormPolicy}.
 *
 * @author Philip Helger
 */
public final class PageSecureUpload extends AbstractAppWebPage
{
  private static final String PARAM_REPO = "repo";
  private static final String PARAM_GROUP = "group";
  private static final String PARAM_ARTIFACT = "artifact";
  private static final String PARAM_VERSION = "version";
  private static final String PARAM_CLASSIFIER = "classifier";
  private static final String PARAM_FILE = "file";
  private static final String PARAM_SHA256 = "sha256";
  private static final String PARAM_CONFIRM = "confirm";
  /** The name of the submit buttons */
  private static final String PARAM_DO = "do";
  private static final String DO_CHECK = "check";
  private static final String DO_UPLOAD = "upload";

  public PageSecureUpload (@NonNull @Nonempty final String sID)
  {
    super (sID, EUploadText.PAGE_NAME);
  }

  @NonNull
  private static String _getCoordinate (final String sGroup,
                                        final String sArtifact,
                                        final String sVersion,
                                        final String sClassifier)
  {
    final StringBuilder aSB = new StringBuilder ();
    aSB.append (sGroup).append (':').append (sArtifact).append (':').append (sVersion);
    if (StringHelper.isNotEmpty (sClassifier))
      aSB.append (':').append (sClassifier);
    return aSB.toString ();
  }

  private void _showResult (@NonNull final WebPageExecutionContext aWPEC,
                            @NonNull final HCNodeList aNodeList,
                            @NonNull final UploadResult aResult)
  {
    final Locale aDisplayLocale = aWPEC.getDisplayLocale ();
    final HCDiv aBox = new HCDiv ();
    aBox.addChild (new HCDiv ().addChild (aResult.getOutcome ().getDisplayText (aDisplayLocale) +
                                          ": " +
                                          aResult.getMessage (aDisplayLocale)));
    final HCUL aUL = new HCUL ();
    if (aResult.getRepositoryID () != null)
      aUL.addItem (new HCDiv ().addChild (EUploadText.RES_REPOSITORY.getDisplayText (aDisplayLocale))
                               .addChild (new HCCode ().addChild (aResult.getRepositoryID ())));
    if (aResult.getCoordinate () != null)
      aUL.addItem (new HCDiv ().addChild (EUploadText.RES_COORDINATE.getDisplayText (aDisplayLocale))
                               .addChild (new HCCode ().addChild (aResult.getCoordinate ())));
    if (aResult.getFileExt () != null)
      aUL.addItem (new HCDiv ().addChild (EUploadText.RES_FILE_EXT.getDisplayText (aDisplayLocale))
                               .addChild (new HCCode ().addChild (aResult.getFileExt ())));
    aUL.addItem (EUploadText.RES_SIZE.getDisplayTextWithArgs (aDisplayLocale, String.valueOf (aResult.getSize ())));
    if (aResult.getSha256 () != null)
      aUL.addItem (new HCDiv ().addChild (EUploadText.RES_SHA256.getDisplayText (aDisplayLocale))
                               .addChild (new HCCode ().addChild (aResult.getSha256 ())));
    aBox.addChild (aUL);
    final ICommonsList <String> aDetails = aResult.getAllDetails ();
    if (aDetails.isNotEmpty ())
    {
      aBox.addChild (new HCDiv ().addChild (EUploadText.RES_FINDINGS.getDisplayText (aDisplayLocale)));
      final HCUL aFindings = new HCUL ();
      for (final String sDetail : aDetails)
        aFindings.addItem (sDetail);
      aBox.addChild (aFindings);
    }

    if (aResult.getOutcome ().isSuccess ())
    {
      aNodeList.addChild (success (aBox));
      if (aResult.getOutcome () == EUploadOutcome.UPLOADED)
        PhormUI.addReloadPart (aNodeList, aWPEC, aResult.getRepositoryID ());
    }
    else
      aNodeList.addChild (error (aBox));
  }

  @Override
  protected void fillContent (@NonNull final WebPageExecutionContext aWPEC)
  {
    final HCNodeList aNodeList = aWPEC.getNodeList ();
    final Locale aDisplayLocale = aWPEC.getDisplayLocale ();

    // Also checked here, in addition to the display filter of the menu item
    if (!SecurityHelper.hasCurrentUserRole (CApp.ROLE_UPLOADER_ID))
    {
      aNodeList.addChild (error (EUploadText.ERR_NO_ROLE.getDisplayText (aDisplayLocale)));
      return;
    }

    final RepositoryLoadResult aLoadResult = RepositoryRegistry.getInstance ().getLoadResult ();
    final ICommonsList <RepositoryEntry> aWritable = aLoadResult.getAllEntries ()
                                                                .getAll (x -> x.isOpen () &&
                                                                              x.getWritable () != ERepositoryAccess.NO);
    if (aWritable.isEmpty ())
    {
      aNodeList.addChild (warnWithRepositoriesLink (aWPEC,
                                                    EUploadText.WARN_NO_WRITABLE_BEFORE,
                                                    EUploadText.WARN_NO_WRITABLE_AFTER));
      return;
    }

    final UploadService aService = UploadService.createDefault ();
    final String sRepoID = aWPEC.params ().getAsStringTrimmed (PARAM_REPO);
    final String sGroup = aWPEC.params ().getAsStringTrimmed (PARAM_GROUP);
    final String sArtifact = aWPEC.params ().getAsStringTrimmed (PARAM_ARTIFACT);
    final String sVersion = aWPEC.params ().getAsStringTrimmed (PARAM_VERSION);
    final String sClassifier = aWPEC.params ().getAsStringTrimmed (PARAM_CLASSIFIER);
    final String sSha256 = aWPEC.params ().getAsStringTrimmed (PARAM_SHA256);
    final String sDo = aWPEC.params ().getAsStringTrimmed (PARAM_DO);

    // Only by POST, as it may write
    if (StringHelper.isNotEmpty (sDo) && isPostWithValidNonce (aWPEC))
    {
      final boolean bUpload = DO_UPLOAD.equals (sDo);
      final String sCoordinate = _getCoordinate (sGroup, sArtifact, sVersion, sClassifier);
      final IFileItem aFile = aWPEC.params ().getAsFileItem (PARAM_FILE);

      // Is the overwrite of an existing artefact possible? Decided by the policy from the version
      boolean bSnapshot = false;
      try
      {
        final DVRCoordinate aCoord = UploadHelper.parseStaticCoordinate (sCoordinate);
        bSnapshot = WormPolicy.isSnapshot (aCoord);
      }
      catch (final IllegalArgumentException ex)
      {
        // Reported by the service
      }

      if (aFile == null || StringHelper.isEmpty (aFile.getNameSecure ()))
        aNodeList.addChild (error (EUploadText.ERR_NO_FILE.getDisplayTextWithArgs (aDisplayLocale,
                                                                                   String.valueOf (aService.getMaxSize ()))));
      else
        if (bUpload && bSnapshot && !aWPEC.params ().isCheckBoxChecked (PARAM_CONFIRM, false))
          aNodeList.addChild (error (EUploadText.ERR_SNAPSHOT_CONFIRM.getDisplayText (aDisplayLocale)));
        else
        {
          final UploadRequest aRequest = new UploadRequest (sRepoID,
                                                            sCoordinate,
                                                            aFile.getNameSecure (),
                                                            aFile.getSize (),
                                                            () -> {
                                                              final byte [] aBytes = aFile.directGet ();
                                                              if (aBytes == null)
                                                                throw new IOException ("No content");
                                                              return aBytes;
                                                            },
                                                            sSha256,
                                                            !bUpload);
          _showResult (aWPEC, aNodeList, aService.upload (aRequest));
        }
    }

    final BootstrapForm aForm = createFormSelfWithNonce (aWPEC);
    aForm.setEncTypeFileUpload ();
    aForm.addChild (divWithCodes (aDisplayLocale, EUploadText.INTRO, "scuba upload", "--dry-run"));
    aForm.addChild (info (EUploadText.INFO_WORM.getDisplayTextWithArgs (aDisplayLocale,
                                                                        String.valueOf (aService.getMaxSize ()))));

    final HCExtSelect aRepoSelect = new HCExtSelect (new RequestField (PARAM_REPO,
                                                                       StringHelper.isEmpty (sRepoID) ? aWritable.getFirstOrNull ()
                                                                                                                 .getID ()
                                                                                                      : sRepoID));
    for (final RepositoryEntry aOne : aWritable)
      aRepoSelect.addOption (aOne.getID (), aOne.getID () + " (" + aOne.getType () + ")");
    aForm.addFormGroup (new BootstrapFormGroup ().setLabelMandatory (EUploadText.LABEL_REPOSITORY.getDisplayText (aDisplayLocale))
                                                 .setCtrl (aRepoSelect));
    aForm.addFormGroup (new BootstrapFormGroup ().setLabelMandatory (EUploadText.LABEL_GROUP_ID.getDisplayText (aDisplayLocale))
                                                 .setCtrl (new HCEdit (new RequestField (PARAM_GROUP, sGroup))));
    aForm.addFormGroup (new BootstrapFormGroup ().setLabelMandatory (EUploadText.LABEL_ARTIFACT_ID.getDisplayText (aDisplayLocale))
                                                 .setCtrl (new HCEdit (new RequestField (PARAM_ARTIFACT, sArtifact))));
    aForm.addFormGroup (new BootstrapFormGroup ().setLabelMandatory (EUploadText.LABEL_VERSION.getDisplayText (aDisplayLocale))
                                                 .setCtrl (new HCEdit (new RequestField (PARAM_VERSION, sVersion)))
                                                 .setHelpText (EUploadText.HELP_VERSION.getDisplayText (aDisplayLocale)));
    aForm.addFormGroup (new BootstrapFormGroup ().setLabel (EUploadText.LABEL_CLASSIFIER.getDisplayText (aDisplayLocale))
                                                 .setCtrl (new HCEdit (new RequestField (PARAM_CLASSIFIER,
                                                                                         sClassifier)))
                                                 .setHelpText (EUploadText.HELP_CLASSIFIER.getDisplayText (aDisplayLocale)));
    aForm.addFormGroup (new BootstrapFormGroup ().setLabelMandatory (EUploadText.LABEL_FILE.getDisplayText (aDisplayLocale))
                                                 .setCtrl (new BootstrapFileUpload (PARAM_FILE, aDisplayLocale)
                                                                                                               .setCustomPlaceholder (EUploadText.NO_FILE_SELECTED.getDisplayText (aDisplayLocale)))
                                                 .setHelpText (EUploadText.HELP_FILE.getDisplayText (aDisplayLocale)));
    aForm.addFormGroup (new BootstrapFormGroup ().setLabel (EUploadText.LABEL_SHA256.getDisplayText (aDisplayLocale))
                                                 .setCtrl (new HCEdit (new RequestField (PARAM_SHA256, sSha256)))
                                                 .setHelpText (EUploadText.HELP_SHA256.getDisplayText (aDisplayLocale)));
    aForm.addFormGroup (new BootstrapFormGroup ().setLabel (EUploadText.LABEL_SNAPSHOT.getDisplayText (aDisplayLocale))
                                                 .setCtrl (new HCCheckBox (new RequestFieldBoolean (PARAM_CONFIRM,
                                                                                                    false)).setValue ("true"))
                                                 .setHelpText (EUploadText.HELP_SNAPSHOT.getDisplayText (aDisplayLocale)));
    aForm.addChild (new BootstrapSubmitButton ().addChild (EUploadText.BUTTON_CHECK.getDisplayText (aDisplayLocale))
                                                .setName (PARAM_DO)
                                                .setValue (DO_CHECK));
    aForm.addChild (new BootstrapSubmitButton ().addChild (EUploadText.BUTTON_UPLOAD.getDisplayText (aDisplayLocale))
                                                .setName (PARAM_DO)
                                                .setValue (DO_UPLOAD));
    aNodeList.addChild (aForm);
  }
}
