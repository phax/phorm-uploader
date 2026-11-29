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
import com.helger.http.EHttpMethod;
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
    super (sID, "Upload");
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
    final HCDiv aBox = new HCDiv ();
    aBox.addChild (new HCDiv ().addChild (aResult.getOutcome ().getDisplayText () + ": " + aResult.getMessage ()));
    final HCUL aUL = new HCUL ();
    if (aResult.getRepositoryID () != null)
      aUL.addItem (new HCDiv ().addChild ("Repository: ").addChild (new HCCode ().addChild (aResult.getRepositoryID ())));
    if (aResult.getCoordinate () != null)
      aUL.addItem (new HCDiv ().addChild ("Coordinate: ").addChild (new HCCode ().addChild (aResult.getCoordinate ())));
    if (aResult.getFileExt () != null)
      aUL.addItem (new HCDiv ().addChild ("File extension: ").addChild (new HCCode ().addChild (aResult.getFileExt ())));
    aUL.addItem ("Size: " + aResult.getSize () + " bytes");
    if (aResult.getSha256 () != null)
      aUL.addItem (new HCDiv ().addChild ("SHA-256: ").addChild (new HCCode ().addChild (aResult.getSha256 ())));
    aBox.addChild (aUL);
    final ICommonsList <String> aDetails = aResult.getAllDetails ();
    if (aDetails.isNotEmpty ())
    {
      aBox.addChild (new HCDiv ().addChild ("Findings of the check:"));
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

    // Also checked here, in addition to the display filter of the menu item
    if (!SecurityHelper.hasCurrentUserRole (CApp.ROLE_UPLOADER_ID))
    {
      aNodeList.addChild (error ("You need the role 'uploader' to upload files."));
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

    final UploadService aService = UploadService.createDefault ();
    final String sRepoID = aWPEC.params ().getAsStringTrimmed (PARAM_REPO);
    final String sGroup = aWPEC.params ().getAsStringTrimmed (PARAM_GROUP);
    final String sArtifact = aWPEC.params ().getAsStringTrimmed (PARAM_ARTIFACT);
    final String sVersion = aWPEC.params ().getAsStringTrimmed (PARAM_VERSION);
    final String sClassifier = aWPEC.params ().getAsStringTrimmed (PARAM_CLASSIFIER);
    final String sSha256 = aWPEC.params ().getAsStringTrimmed (PARAM_SHA256);
    final String sDo = aWPEC.params ().getAsStringTrimmed (PARAM_DO);

    // Only by POST, as it may write
    if (StringHelper.isNotEmpty (sDo) && aWPEC.getRequestScope ().getHttpMethod () == EHttpMethod.POST)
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
        aNodeList.addChild (error ("No file was received. Select a file - it may also be larger than the allowed " +
                                   aService.getMaxSize () +
                                   " bytes."));
      else
        if (bUpload && bSnapshot && !aWPEC.params ().isCheckBoxChecked (PARAM_CONFIRM, false))
          aNodeList.addChild (error ("The version is a SNAPSHOT: an existing artefact with this coordinate would be replaced. Tick the confirmation to upload, and select the file again."));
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

    final BootstrapForm aForm = getUIHandler ().createFormSelf (aWPEC);
    aForm.setEncTypeFileUpload ();
    aForm.addChild (new HCDiv ().addChild ("Upload a file to a repository, or check it only (like ")
                                .addChild (new HCCode ().addChild ("scuba upload"))
                                .addChild (" with and without ")
                                .addChild (new HCCode ().addChild ("--dry-run"))
                                .addChild (")."));
    aForm.addChild (info ("This is a write-once archive: nothing is ever deleted. An existing artefact can only be replaced if its version is a SNAPSHOT version (e.g. 1.0.0-SNAPSHOT); release versions can never be overwritten. The maximum file size is " +
                          aService.getMaxSize () +
                          " bytes."));

    final HCExtSelect aRepoSelect = new HCExtSelect (new RequestField (PARAM_REPO,
                                                                       StringHelper.isEmpty (sRepoID) ? aWritable.getFirstOrNull ()
                                                                                                                  .getID ()
                                                                                                      : sRepoID));
    for (final RepositoryEntry aOne : aWritable)
      aRepoSelect.addOption (aOne.getID (), aOne.getID () + " (" + aOne.getType () + ")");
    aForm.addFormGroup (new BootstrapFormGroup ().setLabelMandatory ("Repository").setCtrl (aRepoSelect));
    aForm.addFormGroup (new BootstrapFormGroup ().setLabelMandatory ("Group ID")
                                                 .setCtrl (new HCEdit (new RequestField (PARAM_GROUP, sGroup))));
    aForm.addFormGroup (new BootstrapFormGroup ().setLabelMandatory ("Artifact ID")
                                                 .setCtrl (new HCEdit (new RequestField (PARAM_ARTIFACT, sArtifact))));
    aForm.addFormGroup (new BootstrapFormGroup ().setLabelMandatory ("Version")
                                                 .setCtrl (new HCEdit (new RequestField (PARAM_VERSION, sVersion)))
                                                 .setHelpText ("A static version like 1.0.0 or 1.0.0-SNAPSHOT"));
    aForm.addFormGroup (new BootstrapFormGroup ().setLabel ("Classifier")
                                                 .setCtrl (new HCEdit (new RequestField (PARAM_CLASSIFIER,
                                                                                          sClassifier)))
                                                 .setHelpText ("Optional fourth part of the coordinate"));
    aForm.addFormGroup (new BootstrapFormGroup ().setLabelMandatory ("File")
                                                 .setCtrl (new BootstrapFileUpload (PARAM_FILE,
                                                                                    aWPEC.getDisplayLocale ()).setCustomPlaceholder ("No file selected"))
                                                 .setHelpText ("The file extension selects the check: .xsd, .sch, .xslt, .xsl or .zip"));
    aForm.addFormGroup (new BootstrapFormGroup ().setLabel ("Expected SHA-256")
                                                 .setCtrl (new HCEdit (new RequestField (PARAM_SHA256, sSha256)))
                                                 .setHelpText ("Optional: the upload is refused if the file has a different hash value"));
    aForm.addFormGroup (new BootstrapFormGroup ().setLabel ("SNAPSHOT version")
                                                 .setCtrl (new HCCheckBox (new RequestFieldBoolean (PARAM_CONFIRM,
                                                                                                     false)).setValue ("true"))
                                                 .setHelpText ("Tick to confirm that an existing artefact with a SNAPSHOT version is replaced (needed for SNAPSHOT versions only)"));
    aForm.addChild (new BootstrapSubmitButton ().addChild ("Check only").setName (PARAM_DO).setValue (DO_CHECK));
    aForm.addChild (new BootstrapSubmitButton ().addChild ("Upload").setName (PARAM_DO).setValue (DO_UPLOAD));
    aNodeList.addChild (aForm);
  }
}
