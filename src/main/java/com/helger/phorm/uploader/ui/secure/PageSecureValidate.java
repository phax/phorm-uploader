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
import com.helger.collection.commons.CommonsArrayList;
import com.helger.collection.commons.ICommonsList;
import com.helger.html.hc.html.forms.HCHiddenField;
import com.helger.html.hc.html.grouping.HCDiv;
import com.helger.html.hc.html.grouping.HCUL;
import com.helger.html.hc.html.tabular.HCCol;
import com.helger.html.hc.html.tabular.HCRow;
import com.helger.html.hc.html.textlevel.HCCode;
import com.helger.html.hc.impl.HCNodeList;
import com.helger.http.EHttpMethod;
import com.helger.phorm.uploader.config.AppSettings;
import com.helger.phorm.uploader.repo.RepositoryEntry;
import com.helger.phorm.uploader.repo.RepositoryRegistry;
import com.helger.phorm.uploader.repo.ValidateService;
import com.helger.phorm.uploader.repo.ValidationResult;
import com.helger.phorm.uploader.ui.AbstractAppWebPage;
import com.helger.photon.bootstrap5.button.BootstrapSubmitButton;
import com.helger.photon.bootstrap5.form.BootstrapForm;
import com.helger.photon.bootstrap5.form.BootstrapFormGroup;
import com.helger.photon.bootstrap5.table.BootstrapTable;
import com.helger.photon.bootstrap5.uictrls.ext.BootstrapFileUpload;
import com.helger.photon.core.form.RequestField;
import com.helger.photon.uicore.css.CPageParam;
import com.helger.photon.uicore.html.select.HCExtSelect;
import com.helger.photon.uicore.page.WebPageExecutionContext;
import com.helger.web.fileupload.IFileItem;

/**
 * Check files without writing anything (like <code>scuba validate</code>): the content check is
 * selected by the file extension of each file.
 *
 * @author Philip Helger
 */
public final class PageSecureValidate extends AbstractAppWebPage
{
  private static final String PARAM_REPO = "repo";
  private static final String PARAM_FILE = "file";
  /** The value of the repository select for "no repository" */
  private static final String REPO_NONE = "";

  public PageSecureValidate (@NonNull @Nonempty final String sID)
  {
    super (sID, "Validate");
  }

  @Override
  protected void fillContent (@NonNull final WebPageExecutionContext aWPEC)
  {
    final HCNodeList aNodeList = aWPEC.getNodeList ();
    final ValidateService aService = ValidateService.createDefault ();
    final ICommonsList <RepositoryEntry> aOpen = RepositoryRegistry.getInstance ()
                                                                   .getLoadResult ()
                                                                   .getAllEntries ()
                                                                   .getAll (RepositoryEntry::isOpen);
    final String sRepoID = aWPEC.params ().getAsStringTrimmed (PARAM_REPO);

    // Only by POST, as the files are uploaded
    if (aWPEC.hasAction (CPageParam.ACTION_PERFORM) && aWPEC.getRequestScope ().getHttpMethod () == EHttpMethod.POST)
    {
      final IFileItem [] aFiles = aWPEC.params ().getAllUploadedFileItemsComplete ().get (PARAM_FILE);
      final ICommonsList <IFileItem> aSelected = new CommonsArrayList <> ();
      if (aFiles != null)
        for (final IFileItem aFile : aFiles)
          if (aFile != null && StringHelper.isNotEmpty (aFile.getNameSecure ()))
            aSelected.add (aFile);

      if (aSelected.isEmpty ())
        aNodeList.addChild (error ("No file was received. Select up to " +
                                   AppSettings.MAX_VALIDATE_FILES +
                                   " files - each may have at most " +
                                   aService.getMaxSize () +
                                   " bytes."));
      else
        if (aSelected.size () > AppSettings.MAX_VALIDATE_FILES)
          aNodeList.addChild (error ("At most " + AppSettings.MAX_VALIDATE_FILES + " files can be checked at once."));
        else
        {
          final BootstrapTable aTable = new BootstrapTable (HCCol.star (),
                                                            HCCol.star (),
                                                            HCCol.star (),
                                                            HCCol.star (),
                                                            HCCol.star ());
          aTable.addHeaderRow ().addCells ("File", "Extension", "Valid", "SHA-256", "Result");
          int nInvalid = 0;
          for (final IFileItem aFile : aSelected)
          {
            final ValidationResult aResult = aService.validate (sRepoID,
                                                                aFile.getNameSecure (),
                                                                aFile.getSize (),
                                                                () -> {
                                                                  final byte [] aBytes = aFile.directGet ();
                                                                  if (aBytes == null)
                                                                    throw new IOException ("No content");
                                                                  return aBytes;
                                                                });
            if (!aResult.isValid ())
              nInvalid++;
            final HCRow aRow = aTable.addBodyRow ();
            aRow.addCell (aResult.getFileName ());
            aRow.addCell (aResult.getFileExt () == null ? "" : aResult.getFileExt ());
            aRow.addCell (aResult.isValid () ? "Yes" : "No");
            aRow.addCell (aResult.getSha256 () == null ? new HCDiv () : new HCCode ().addChild (aResult.getSha256 ()));
            final HCDiv aMessages = new HCDiv ().addChild (aResult.getMessage ());
            final ICommonsList <String> aDetails = aResult.getAllDetails ();
            if (aDetails.isNotEmpty ())
            {
              final HCUL aUL = new HCUL ();
              for (final String sDetail : aDetails)
                aUL.addItem (sDetail);
              aMessages.addChild (aUL);
            }
            aRow.addCell (aMessages);
          }
          if (nInvalid == 0)
            aNodeList.addChild (success ("All " + aSelected.size () + " file(s) are valid."));
          else
            aNodeList.addChild (error (nInvalid + " of " + aSelected.size () + " file(s) are not valid."));
          aNodeList.addChild (aTable);
        }
    }

    final BootstrapForm aForm = getUIHandler ().createFormSelf (aWPEC);
    aForm.setEncTypeFileUpload ();
    aForm.addChild (new HCHiddenField (CPageParam.PARAM_ACTION,
                                                                      CPageParam.ACTION_PERFORM));
    aForm.addChild (new HCDiv ().addChild ("Check files without uploading them (like ")
                                .addChild (new HCCode ().addChild ("scuba validate"))
                                .addChild ("). The file extension selects the check: .xsd, .sch, .xslt, .xsl or .zip."));
    final HCExtSelect aRepoSelect = new HCExtSelect (new RequestField (PARAM_REPO, StringHelper.isEmpty (sRepoID) ? REPO_NONE : sRepoID));
    aRepoSelect.addOption (REPO_NONE, "None (references are not resolved)");
    for (final RepositoryEntry aOne : aOpen)
      aRepoSelect.addOption (aOne.getID (), aOne.getID () + " (" + aOne.getType () + ")");
    aForm.addFormGroup (new BootstrapFormGroup ().setLabel ("Repository")
                                                 .setCtrl (aRepoSelect)
                                                 .setHelpText ("Optional: references of the files are resolved against this repository"));
    final BootstrapFileUpload aUpload = new BootstrapFileUpload (PARAM_FILE, aWPEC.getDisplayLocale ());
    aUpload.setCustomPlaceholder ("No files selected");
    aUpload.getEditFile ().setMultiple (true);
    aForm.addFormGroup (new BootstrapFormGroup ().setLabelMandatory ("Files")
                                                 .setCtrl (aUpload)
                                                 .setHelpText ("Up to " +
                                                               AppSettings.MAX_VALIDATE_FILES +
                                                               " files of at most " +
                                                               aService.getMaxSize () +
                                                               " bytes each"));
    aForm.addChild (new BootstrapSubmitButton ().addChild ("Validate"));
    aNodeList.addChild (aForm);
  }
}
