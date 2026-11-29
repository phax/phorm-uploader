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

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Locale;

import javax.xml.XMLConstants;
import javax.xml.transform.ErrorListener;
import javax.xml.transform.TransformerException;
import javax.xml.transform.TransformerFactory;
import javax.xml.transform.stream.StreamSource;

import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.w3c.dom.Document;
import org.w3c.dom.Node;

import com.helger.base.enforce.ValueEnforcer;
import com.helger.base.io.nonblocking.NonBlockingByteArrayInputStream;
import com.helger.base.log.ILogHandler;
import com.helger.base.string.StringHelper;
import com.helger.base.string.StringHex;
import com.helger.collection.commons.CommonsArrayList;
import com.helger.collection.commons.ICommonsList;
import com.helger.diagnostics.error.IError;
import com.helger.diagnostics.error.SingleError;
import com.helger.diagnostics.error.level.EErrorLevel;
import com.helger.diagnostics.error.list.ErrorList;
import com.helger.diver.api.coord.DVRCoordinate;
import com.helger.diver.repo.IRepoStorageReadItem;
import com.helger.diver.repo.RepoStorageKeyOfArtefact;
import com.helger.diver.repo.toc.IRepoStorageWithToc;
import com.helger.io.resource.inmemory.ReadableResourceByteArray;
import com.helger.phive.ves.engine.load.VESLoader;
import com.helger.phive.ves.model.v1.VES1Marshaller;
import com.helger.phive.ves.v10.VesLicenseType;
import com.helger.phive.ves.v10.VesResourceType;
import com.helger.phive.ves.v10.VesSchematronType;
import com.helger.phive.ves.v10.VesType;
import com.helger.phive.xml.schematron.SchematronZipResolver;
import com.helger.phive.xml.zip.InMemoryZipContent;
import com.helger.phorm.uploader.config.AppSettings;
import com.helger.schematron.enginefactory.SchematronEngineSettings;
import com.helger.schematron.enginefactory.SchematronXsltCreator;
import com.helger.schematron.errorhandler.WrappedCollectingPSErrorHandler;
import com.helger.schematron.exchange.PSReader;
import com.helger.schematron.model.PSSchema;
import com.helger.scuba.validator.UploadContentValidator;

/**
 * The service behind the wizard "Publish Schematron / XSLT": a Schematron (a single
 * <code>.sch</code> or a <code>.zip</code> with the Schematron and the files it includes) or an XSLT
 * is uploaded as resource and a VES that refers to it is generated and uploaded. The flow is the one
 * of the {@link XsdWizardService}:
 * <ul>
 * <li>{@link #plan(SchematronWizardRequest)} is the check (dry run): nothing is written.</li>
 * <li>{@link #commit(SchematronWizardRequest, boolean)} checks again under the write lock of the
 * repository, writes the resource first and the VES last, always through the
 * {@link UploadService}.</li>
 * </ul>
 * The modes: the Schematron as is (resource type <code>sch</code> and an engine in the VES), the
 * Schematron transpiled to XSLT before the upload (resource type <code>xslt</code>, no engine, the
 * Schematron itself is not uploaded) and an XSLT as is (single file). A ZIP is resolved in memory
 * with the {@link SchematronZipResolver} of phive: includes and abstract patterns are resolved, so
 * the stored Schematron (or the XSLT created from it) is not byte-identical to the main file of the
 * ZIP; the hash of the uploaded file goes to the audit record.
 *
 * @author Philip Helger
 */
public final class SchematronWizardService
{
  /** The audit action of a commit attempt */
  public static final String AUDIT_ACTION = "schematron-wizard";

  private static final Logger LOGGER = LoggerFactory.getLogger (SchematronWizardService.class);

  private static final String XSL_NAMESPACE_URI = "http://www.w3.org/1999/XSL/Transform";
  private static final String SAXON_TRANSFORMER_FACTORY = "net.sf.saxon.TransformerFactoryImpl";

  private final RepositoryRegistry m_aRegistry;
  private final UploadService m_aUploadService;
  private final long m_nLockTimeoutMillis;
  private final long m_nZipMaxUnzippedSize;
  private final int m_nZipMaxEntryCount;

  /**
   * Constructor
   *
   * @param aRegistry
   *        The repository registry. May not be <code>null</code>.
   * @param aUploadService
   *        The service that writes the artefacts. It must use the same registry. May not be
   *        <code>null</code>.
   * @param nLockTimeoutMillis
   *        The maximum duration in milliseconds to wait for the write lock of a repository.
   * @param nZipMaxUnzippedSize
   *        The maximum number of bytes of all entries of an uploaded ZIP together.
   * @param nZipMaxEntryCount
   *        The maximum number of entries of an uploaded ZIP.
   */
  public SchematronWizardService (@NonNull final RepositoryRegistry aRegistry,
                                  @NonNull final UploadService aUploadService,
                                  final long nLockTimeoutMillis,
                                  final long nZipMaxUnzippedSize,
                                  final int nZipMaxEntryCount)
  {
    ValueEnforcer.notNull (aRegistry, "Registry");
    ValueEnforcer.notNull (aUploadService, "UploadService");
    m_aRegistry = aRegistry;
    m_aUploadService = aUploadService;
    m_nLockTimeoutMillis = nLockTimeoutMillis;
    m_nZipMaxUnzippedSize = nZipMaxUnzippedSize;
    m_nZipMaxEntryCount = nZipMaxEntryCount;
  }

  /**
   * @return A service on the global repository registry with the limits of the configuration.
   */
  @NonNull
  public static SchematronWizardService createDefault ()
  {
    return new SchematronWizardService (RepositoryRegistry.getInstance (),
                                        UploadService.createDefault (),
                                        AppSettings.getUploadLockTimeoutMillis (),
                                        AppSettings.getUploadZipMaxUnzippedSize (),
                                        AppSettings.getUploadZipMaxEntryCount ());
  }

  /**
   * @return The version of ph-schematron that does the conversion, <code>unknown</code> if it
   *         cannot be determined. It is part of the audit record and of the header of a transpiled
   *         XSLT, because the result depends on it.
   */
  @NonNull
  public static String getSchematronVersion ()
  {
    final String ret = SchematronXsltCreator.class.getPackage ().getImplementationVersion ();
    return StringHelper.isEmpty (ret) ? "unknown" : ret;
  }

  private static void _addErrors (@NonNull final ErrorList aErrorList,
                                  @NonNull final ICommonsList <String> aErrors,
                                  @NonNull final ICommonsList <String> aWarnings)
  {
    for (final IError aError : aErrorList)
      if (aError.getErrorLevel ().isGE (EErrorLevel.ERROR))
        aErrors.add (aError.getAsStringLocaleIndepdent ());
      else
        aWarnings.add (aError.getAsStringLocaleIndepdent ());
  }

  /**
   * Run the content check of ph-scuba for the extension, like the upload of that file does.
   *
   * @return <code>true</code> if the content is valid
   */
  private static boolean _validateContent (@NonNull final UploadContentValidator aValidator,
                                           @NonNull final String sFileExt,
                                           @NonNull final byte [] aContent,
                                           @NonNull final String sLabel,
                                           @NonNull final ICommonsList <String> aErrors,
                                           @NonNull final ICommonsList <String> aWarnings)
  {
    final ICommonsList <String> aDetails = new CommonsArrayList <> ();
    try
    {
      if (!UploadService.validateContent (aValidator, sFileExt, aContent, aDetails))
      {
        aErrors.add ("The " + sLabel + " is not valid:");
        aErrors.addAll (aDetails);
        return false;
      }
      aWarnings.addAll (aDetails);
      return true;
    }
    catch (final IOException | RuntimeException ex)
    {
      LOGGER.warn ("Failed to check the Schematron wizard content: " +
                   ex.getClass ().getName () +
                   " - " +
                   ex.getMessage ());
      aErrors.add ("The " + sLabel + " could not be checked");
      return false;
    }
  }

  /**
   * A single Schematron: it must be readable and must not include other files, because phive does
   * not resolve them for a stored Schematron.
   */
  private static boolean _checkSingleSch (@NonNull final byte [] aContent,
                                          @NonNull final ICommonsList <String> aErrors,
                                          @NonNull final ICommonsList <String> aWarnings)
  {
    final ErrorList aErrorList = new ErrorList ();
    final ICommonsList <String> aIncludes = new CommonsArrayList <> ();
    try
    {
      final PSReader aReader = new PSReader (new ReadableResourceByteArray ("upload.sch", aContent),
                                             new WrappedCollectingPSErrorHandler (aErrorList),
                                             null);
      aReader.setSchematronIncludeResolver (sHref -> {
        aIncludes.add (sHref);
        throw new IOException ("Includes are not resolved for a single Schematron");
      });
      final PSSchema aSchema = aReader.readSchema ();
      if (aSchema.hasAnyInclude () && aIncludes.isEmpty ())
        aIncludes.add ("(include)");
    }
    catch (final Exception ex)
    {
      if (aIncludes.isEmpty ())
        aErrorList.add (SingleError.builderError ().errorText ("The Schematron could not be read: " + ex.getMessage ()).build ());
    }
    for (final String sHref : aIncludes)
      aErrors.add ("The Schematron includes '" +
                   sHref +
                   "'. A single Schematron cannot include other files - upload a ZIP that contains the Schematron and all the files it includes instead");
    _addErrors (aErrorList, aErrors, aWarnings);
    return aErrors.isEmpty ();
  }

  /**
   * Compile an XSLT with Saxon, the XSLT processor of phorm, without resolving anything from the
   * file system or the network.
   */
  private static void _compileXslt (@NonNull final byte [] aContent,
                                    @NonNull final ICommonsList <String> aErrors,
                                    @NonNull final ICommonsList <String> aWarnings)
  {
    final ICommonsList <String> aCompileErrors = new CommonsArrayList <> ();
    try
    {
      final TransformerFactory aTF = TransformerFactory.newInstance (SAXON_TRANSFORMER_FACTORY, null);
      aTF.setFeature (XMLConstants.FEATURE_SECURE_PROCESSING, true);
      aTF.setURIResolver ( (sHref, sBase) -> {
        throw new TransformerException ("The XSLT refers to '" +
                                        sHref +
                                        "'. Only a single XSLT file is supported, without xsl:include or xsl:import");
      });
      aTF.setErrorListener (new ErrorListener ()
      {
        public void warning (final TransformerException ex)
        {
          aWarnings.add ("XSLT: " + ex.getMessageAndLocation ());
        }

        public void error (final TransformerException ex)
        {
          aCompileErrors.add ("XSLT: " + ex.getMessageAndLocation ());
        }

        public void fatalError (final TransformerException ex)
        {
          aCompileErrors.add ("XSLT: " + ex.getMessageAndLocation ());
        }
      });
      try (final InputStream aIS = new NonBlockingByteArrayInputStream (aContent))
      {
        aTF.newTemplates (new StreamSource (aIS, "upload.xslt"));
      }
    }
    catch (final TransformerException | IOException | RuntimeException ex)
    {
      if (aCompileErrors.isEmpty ())
        aCompileErrors.add ("The XSLT could not be compiled: " + ex.getMessage ());
    }
    aErrors.addAll (aCompileErrors);
  }

  /**
   * An XSLT must be a single file: no <code>xsl:include</code> and no <code>xsl:import</code>.
   */
  private static void _checkSingleXslt (@NonNull final byte [] aContent, @NonNull final ICommonsList <String> aErrors)
  {
    try (final InputStream aIS = new NonBlockingByteArrayInputStream (aContent))
    {
      final Document aDoc = XsdReferenceChecker.parseXML (aIS);
      if (aDoc != null && aDoc.getDocumentElement () != null)
        for (Node aChild = aDoc.getDocumentElement ().getFirstChild (); aChild != null; aChild = aChild.getNextSibling ())
          if (aChild.getNodeType () == Node.ELEMENT_NODE && XSL_NAMESPACE_URI.equals (aChild.getNamespaceURI ()))
          {
            final String sName = aChild.getLocalName ();
            if ("include".equals (sName) || "import".equals (sName))
            {
              final String sHref = aChild.getAttributes ().getNamedItem ("href") == null ? ""
                                                                                         : aChild.getAttributes ()
                                                                                                 .getNamedItem ("href")
                                                                                                 .getNodeValue ();
              aErrors.add ("The XSLT uses xsl:" +
                           sName +
                           " of '" +
                           sHref +
                           "'. Only a single XSLT file is supported, without xsl:include or xsl:import");
            }
          }
    }
    catch (final IOException ex)
    {
      // Cannot happen for a byte array
      aErrors.add ("The XSLT could not be read");
    }
  }

  /**
   * Read a ZIP, determine the main Schematron and resolve it in memory.
   *
   * @return The resolved, self-contained Schematron or <code>null</code> on error
   */
  @Nullable
  private byte [] _resolveZip (@NonNull final SchematronWizardRequest aRequest,
                               @NonNull final ICommonsList <String> aErrors,
                               @NonNull final ICommonsList <String> aWarnings,
                               @NonNull final ICommonsList <String> aInfos,
                               @NonNull final ICommonsList <String> aCandidates,
                               @NonNull final String [] aMainOut)
  {
    final ErrorList aZipErrors = new ErrorList ();
    final InMemoryZipContent aZip;
    try (final InputStream aIS = new NonBlockingByteArrayInputStream (aRequest.getContent ()))
    {
      aZip = InMemoryZipContent.readZip (aIS, m_nZipMaxUnzippedSize, m_nZipMaxEntryCount, "The ZIP", aZipErrors);
    }
    catch (final IOException | RuntimeException ex)
    {
      aErrors.add ("The ZIP could not be read");
      return null;
    }
    if (aZip == null)
    {
      _addErrors (aZipErrors, aErrors, aWarnings);
      if (aErrors.isEmpty ())
        aErrors.add ("The ZIP could not be read");
      return null;
    }

    for (final String sPath : aZip.getAllEntryPaths ())
      if (sPath.toLowerCase (Locale.ROOT).endsWith (".sch"))
        aCandidates.add (sPath.startsWith ("/") ? sPath.substring (1) : sPath);
    if (aCandidates.isEmpty ())
    {
      aErrors.add ("The ZIP contains no Schematron (file extension .sch)");
      return null;
    }

    String sMain = InMemoryZipContent.getUnifiedPath (aRequest.getMain ());
    if (StringHelper.isEmpty (sMain))
    {
      if (aCandidates.size () == 1)
      {
        sMain = InMemoryZipContent.getUnifiedPath (aCandidates.getFirstOrNull ());
        aInfos.add ("The ZIP contains exactly one Schematron, '" +
                    aCandidates.getFirstOrNull () +
                    "' is used as main Schematron");
      }
      else
      {
        aErrors.add ("The ZIP contains " +
                     aCandidates.size () +
                     " Schematrons: select the main Schematron, the one that includes the others");
        return null;
      }
    }
    if (!aZip.containsEntry (sMain))
    {
      aErrors.add ("The ZIP does not contain the main Schematron '" + sMain + "'");
      return null;
    }
    if (!sMain.toLowerCase (Locale.ROOT).endsWith (".sch"))
    {
      aErrors.add ("The main Schematron '" + sMain + "' must have the file extension .sch");
      return null;
    }

    final ErrorList aResolveErrors = new ErrorList ();
    final PSSchema aSchema = new SchematronZipResolver ().setMaxUnzippedSize (m_nZipMaxUnzippedSize)
                                                         .setMaxZipEntryCount (m_nZipMaxEntryCount)
                                                         .getResolvedSchematron (aZip, sMain, aResolveErrors);
    _addErrors (aResolveErrors, aErrors, aWarnings);
    if (aSchema == null)
    {
      if (aErrors.isEmpty ())
        aErrors.add ("The Schematron of the ZIP could not be resolved");
      return null;
    }

    aMainOut[0] = sMain.startsWith ("/") ? sMain.substring (1) : sMain;
    aInfos.add ("The ZIP has " +
                aZip.getEntryCount () +
                " entries, " +
                aZip.getTotalUncompressedBytes () +
                " bytes unzipped; the includes and abstract patterns of '" +
                aMainOut[0] +
                "' were resolved in memory into one Schematron. The stored file is therefore not identical to the main file of the ZIP");
    return SchematronZipResolver.getSchematronAsBytes (aSchema);
  }

  /**
   * The comment at the start of a transpiled XSLT. It names the input, the engine and the version
   * of ph-schematron. It is the same for the same input, engine and version, in contrast to the
   * rest of the XSLT: SchXslt and SchXslt2 derive names in the XSLT from <code>generate-id</code>,
   * which differs from run to run.
   */
  @NonNull
  private static String _createXsltHeader (final byte @NonNull [] aSchBytes,
                                           @NonNull final ESchematronWizardEngine eEngine)
  {
    return " Transpiled by phorm-uploader from a Schematron with SHA-256 " +
           UploadHelper.getSha256Hex (aSchBytes) +
           " using the engine " +
           eEngine.getID () +
           " of ph-schematron " +
           getSchematronVersion () +
           " ";
  }

  /**
   * Convert a Schematron to an XSLT in memory.
   *
   * @return The XSLT or <code>null</code> on error
   */
  @Nullable
  private static byte [] _transpile (final byte @NonNull [] aSchBytes,
                                     @NonNull final ESchematronWizardEngine eEngine,
                                     @NonNull final ICommonsList <String> aErrors,
                                     @NonNull final ICommonsList <String> aWarnings,
                                     @NonNull final ICommonsList <String> aInfos,
                                     @NonNull final String [] aHeaderOut)
  {
    final ICommonsList <String> aConversionErrors = new CommonsArrayList <> ();
    final ErrorListener aListener = new ErrorListener ()
    {
      public void warning (final TransformerException ex)
      {
        aWarnings.add ("Conversion: " + ex.getMessageAndLocation ());
      }

      public void error (final TransformerException ex)
      {
        aConversionErrors.add ("Conversion: " + ex.getMessageAndLocation ());
      }

      public void fatalError (final TransformerException ex)
      {
        aConversionErrors.add ("Conversion: " + ex.getMessageAndLocation ());
      }
    };

    final String sHeader = _createXsltHeader (aSchBytes, eEngine);
    aHeaderOut[0] = sHeader;
    try
    {
      final SchematronEngineSettings aSettings = new SchematronEngineSettings ().setEngine (eEngine.getEngine ());
      final String sXslt = new SchematronXsltCreator (aSettings,
                                                      ILogHandler.createNoOp ()).setXsltHeader (sHeader)
                                                                                .createXsltString (new ReadableResourceByteArray ("schematron-" +
                                                                                                                                  UploadHelper.getSha256Hex (aSchBytes) +
                                                                                                                                  ".sch",
                                                                                                                                  aSchBytes),
                                                                                                   aListener);
      if (aConversionErrors.isEmpty ())
      {
        final byte [] ret = sXslt.getBytes (StandardCharsets.UTF_8);
        aInfos.add ("The Schematron was converted to an XSLT of " +
                    ret.length +
                    " bytes (SHA-256 " +
                    UploadHelper.getSha256Hex (ret) +
                    ") with the engine " +
                    eEngine.getDisplayText () +
                    " of ph-schematron " +
                    getSchematronVersion ());
        return ret;
      }
    }
    catch (final Exception ex)
    {
      LOGGER.warn ("Failed to convert a Schematron to XSLT: " + ex.getClass ().getName () + " - " + ex.getMessage ());
      aConversionErrors.add ("The Schematron could not be converted to XSLT: " + ex.getMessage ());
      if (ex.getCause () != null && ex.getCause ().getMessage () != null)
        aConversionErrors.add ("Cause: " + ex.getCause ().getMessage ());
    }
    aErrors.addAll (aConversionErrors);
    return null;
  }

  /**
   * Check the file and create the bytes of the resource that is uploaded.
   *
   * @return The bytes of the resource or <code>null</code> on error
   */
  @Nullable
  private byte [] _prepareResource (@NonNull final UploadContentValidator aValidator,
                                    @NonNull final SchematronWizardRequest aRequest,
                                    @NonNull final ICommonsList <String> aErrors,
                                    @NonNull final ICommonsList <String> aWarnings,
                                    @NonNull final ICommonsList <String> aInfos,
                                    @NonNull final ICommonsList <String> aCandidates,
                                    @NonNull final String [] aMainOut,
                                    @NonNull final String [] aHeaderOut)
  {
    final ESchematronWizardMode eMode = aRequest.getMode ();
    final int nStartErrors = aErrors.size ();

    if (aRequest.isXsltInput ())
    {
      final byte [] aContent = aRequest.getContent ();
      if (!_validateContent (aValidator, ".xslt", aContent, "XSLT", aErrors, aWarnings))
        return null;
      _checkSingleXslt (aContent, aErrors);
      if (aErrors.size () > nStartErrors)
        return null;
      _compileXslt (aContent, aErrors, aWarnings);
      return aErrors.size () > nStartErrors ? null : aContent;
    }

    // A Schematron
    final byte [] aSchBytes;
    if (aRequest.isZipInput ())
    {
      aSchBytes = _resolveZip (aRequest, aErrors, aWarnings, aInfos, aCandidates, aMainOut);
      if (aSchBytes == null)
        return null;
      if (!_validateContent (aValidator, ".sch", aSchBytes, "resolved Schematron", aErrors, aWarnings))
        return null;
    }
    else
    {
      aSchBytes = aRequest.getContent ();
      if (!_checkSingleSch (aSchBytes, aErrors, aWarnings))
        return null;
      if (!_validateContent (aValidator, ".sch", aSchBytes, "Schematron", aErrors, aWarnings))
        return null;
    }

    if (eMode == ESchematronWizardMode.AS_IS)
      return aSchBytes;

    // Transpile
    final byte [] aXslt = _transpile (aSchBytes, aRequest.getEngine (), aErrors, aWarnings, aInfos, aHeaderOut);
    if (aXslt == null)
      return null;
    if (!_validateContent (aValidator, ".xslt", aXslt, "created XSLT", aErrors, aWarnings))
      return null;
    _compileXslt (aXslt, aErrors, aWarnings);
    return aErrors.size () > nStartErrors ? null : aXslt;
  }

  /**
   * SchXslt and SchXslt2 create an XSLT that differs from run to run (generated names), so the
   * wizard could not be run again after a run that stopped halfway: the XSLT in the repository
   * differs from the new one. If the XSLT in the repository starts with the same header (same
   * input, engine and ph-schematron version), it counts as the same result and is used.
   *
   * @return The existing XSLT if it is equivalent, else the new one
   */
  private static byte @NonNull [] _adoptEquivalentXslt (@NonNull final IRepoStorageWithToc aStorage,
                                                        @NonNull final DVRCoordinate aResCoord,
                                                        final byte @NonNull [] aNewXslt,
                                                        @NonNull final String sHeader,
                                                        @NonNull final ICommonsList <String> aInfos)
  {
    final RepoStorageKeyOfArtefact aKey = RepoStorageKeyOfArtefact.of (aResCoord, ESchematronWizardMode.TRANSPILE.getResourceFileExt ());
    final IRepoStorageReadItem aItem = aStorage.exists (aKey) ? aStorage.read (aKey) : null;
    if (aItem == null)
      return aNewXslt;
    try (final InputStream aIS = aItem.getContent ().getInputStream ())
    {
      final byte [] aExisting = aIS.readAllBytes ();
      if (!Arrays.equals (aExisting, aNewXslt) &&
          new String (aExisting, StandardCharsets.UTF_8).contains ("<!--" + sHeader + "-->"))
      {
        aInfos.add ("The XSLT in the repository was created from the same Schematron with the same engine and the same version of ph-schematron. The names inside an XSLT of SchXslt and SchXslt2 differ from run to run, so the XSLT of the repository is kept");
        return aExisting;
      }
    }
    catch (final IOException ex)
    {
      // Handled like a different content
    }
    return aNewXslt;
  }

  @NonNull
  private static VesType _createVES (@NonNull final SchematronWizardRequest aRequest,
                                     @NonNull final DVRCoordinate aVesCoord,
                                     @NonNull final DVRCoordinate aResCoord,
                                     @Nullable final DVRCoordinate aRequires,
                                     @NonNull final ICommonsList <String> aErrors)
  {
    final VesType ret = WizardSupport.createVesBase (aRequest, aVesCoord, aRequires, aErrors);

    final ESchematronWizardMode eMode = aRequest.getMode ();
    final VesResourceType aRes = new VesResourceType ();
    aRes.setGroupId (aResCoord.getGroupID ());
    aRes.setArtifactId (aResCoord.getArtifactID ());
    aRes.setVersion (WizardSupport.canonicalVersion (aResCoord));
    aRes.setType (eMode.getResourceType ());
    final VesSchematronType aSch = new VesSchematronType ();
    aSch.setResource (aRes);
    // The engine is only valid for the resource type "sch"; phive warns for "xslt"
    if (eMode == ESchematronWizardMode.AS_IS)
      aSch.setEngine (aRequest.getEngine ().getID ());
    ret.addSchematron (aSch);
    return ret;
  }

  @NonNull
  private WizardPlan _plan (@NonNull final RepositoryEntry aEntry, @NonNull final SchematronWizardRequest aRequest)
  {
    final ICommonsList <String> aErrors = new CommonsArrayList <> ();
    final ICommonsList <String> aWarnings = new CommonsArrayList <> ();
    final ICommonsList <String> aInfos = new CommonsArrayList <> ();
    final ICommonsList <String> aCandidates = new CommonsArrayList <> ();
    final ICommonsList <WizardPlanItem> aItems = new CommonsArrayList <> ();
    final IRepoStorageWithToc aStorage = aEntry.getStorage ().getRepoStorage ();
    final String sRepoID = aEntry.getID ();
    final ESchematronWizardMode eMode = aRequest.getMode ();

    if (aEntry.getWritable () == ERepositoryAccess.NO || !aStorage.canWrite ())
      aErrors.add ("The repository '" + sRepoID + "' is not writable (see the page 'Repositories')");

    // The version suggestion is also useful if the input is not yet complete
    final VersionSuggestion aSuggestion = WizardSupport.createSuggestion (aEntry,
                                                                         aRequest.getGroupID (),
                                                                         aRequest.getArtifactID ());

    // Coordinates
    final DVRCoordinate aVesCoord = WizardSupport.parseCoordinate ("VES",
                                                                   aRequest.getGroupID (),
                                                                   aRequest.getArtifactID (),
                                                                   aRequest.getVersion (),
                                                                   aErrors);
    final DVRCoordinate aResCoord = WizardSupport.parseCoordinate ("resource",
                                                                   aRequest.getGroupID (),
                                                                   aRequest.getResourceArtifactID (),
                                                                   aRequest.getResourceVersion (),
                                                                   aErrors);
    if (aRequest.getName () == null)
      aErrors.add ("The name of the VES is missing");
    if (aVesCoord != null &&
        aResCoord != null &&
        aVesCoord.getArtifactID ().equals (aResCoord.getArtifactID ()))
      aErrors.add ("The artifact ID of the resource must differ from the artifact ID of the VES");

    // File and mode
    if (aRequest.getFileName () == null)
      aErrors.add ("No file was selected");
    else
      if (!aRequest.isSupportedInput ())
        aErrors.add ("The file extension must be .sch (a Schematron), .zip (a Schematron with all the files it includes) or .xslt / .xsl (a single XSLT)");
      else
        if (aRequest.getContent ().length == 0)
          aErrors.add ("The file is empty");
        else
          if (aRequest.getContent ().length > m_aUploadService.getMaxSize ())
            aErrors.add ("The file has " +
                         aRequest.getContent ().length +
                         " bytes but at most " +
                         m_aUploadService.getMaxSize () +
                         " bytes are allowed");
          else
            if (aRequest.isXsltInput () && eMode != ESchematronWizardMode.XSLT)
              aErrors.add ("An XSLT file can only be uploaded in the mode '" +
                           ESchematronWizardMode.XSLT.getDisplayText () +
                           "'");
            else
              if (!aRequest.isXsltInput () && eMode == ESchematronWizardMode.XSLT)
                aErrors.add ("The mode '" +
                             ESchematronWizardMode.XSLT.getDisplayText () +
                             "' needs an XSLT file (.xslt or .xsl)");

    // Requires: a VES of the same repository or a rule set built into phorm
    final DVRCoordinate aRequires = WizardSupport.checkRequires (aRequest,
                                                                  aVesCoord,
                                                                  aStorage,
                                                                  sRepoID,
                                                                  m_aUploadService.getBuiltInResolver (),
                                                                  aErrors,
                                                                  aInfos);

    // Content of the file
    final UploadContentValidator aValidator = m_aUploadService.createContentValidator (aStorage);
    final String [] aMainOut = new String [1];
    final String [] aHeaderOut = new String [1];
    byte [] aResBytes = null;
    if (aErrors.isEmpty ())
      aResBytes = _prepareResource (aValidator, aRequest, aErrors, aWarnings, aInfos, aCandidates, aMainOut, aHeaderOut);
    if (aResBytes != null && aHeaderOut[0] != null && aResCoord != null)
      aResBytes = _adoptEquivalentXslt (aStorage, aResCoord, aResBytes, aHeaderOut[0], aInfos);

    // The VES and its check against the repository, where the resource is not yet written
    String sVesXml = null;
    if (aErrors.isEmpty () && aResBytes != null && aVesCoord != null && aResCoord != null)
    {
      final VesType aVes = _createVES (aRequest, aVesCoord, aResCoord, aRequires, aErrors);
      if (aErrors.isEmpty ())
      {
        final byte [] aVesBytes = WizardSupport.marshalVES (aVes);
        if (aVesBytes == null)
          aErrors.add ("The VES could not be generated");
        else
        {
          sVesXml = new String (aVesBytes, StandardCharsets.UTF_8);
          final byte [] aVesSha256 = WizardSupport.sha256 (aVesBytes);
          final byte [] aResSha256 = WizardSupport.sha256 (aResBytes);
          final String sResExt = eMode.getResourceFileExt ();

          // The same checks as ph-scuba runs on upload of a VES, on a view of the repository that
          // contains the resource already
          final PendingArtefactsOverlayStorage aOverlay = new PendingArtefactsOverlayStorage (aStorage).addPending (RepoStorageKeyOfArtefact.of (aResCoord,
                                                                                                                                              sResExt),
                                                                                                                    aResBytes,
                                                                                                                    aResSha256);
          _validateContent (m_aUploadService.createContentValidator (aOverlay),
                            VESLoader.FILE_EXT_VES,
                            aVesBytes,
                            "generated VES",
                            aErrors,
                            aWarnings);

          if (aErrors.isEmpty ())
          {
            // Resource first, VES last
            aItems.add (new WizardPlanItem (false,
                                            aResCoord.getAsSingleID (),
                                            sResExt,
                                            aResBytes.length,
                                            StringHex.getHexEncoded (aResSha256),
                                            WizardSupport.getState (aStorage,
                                                                    aResCoord,
                                                                    sResExt,
                                                                    StringHex.getHexEncoded (aResSha256))));
            aItems.add (new WizardPlanItem (true,
                                            aVesCoord.getAsSingleID (),
                                            VESLoader.FILE_EXT_VES,
                                            aVesBytes.length,
                                            StringHex.getHexEncoded (aVesSha256),
                                            WizardSupport.getState (aStorage,
                                                                    aVesCoord,
                                                                    VESLoader.FILE_EXT_VES,
                                                                    StringHex.getHexEncoded (aVesSha256))));
            for (final WizardPlanItem aItem : aItems)
              if (aItem.getState () == EWizardItemState.CONFLICT)
                aErrors.add ("'" +
                             aItem.getCoordinate () +
                             "' (" +
                             aItem.getFileExt () +
                             ") already exists in the repository with different content and cannot be overwritten: only SNAPSHOT versions may be overwritten. Choose a new version.");
          }
        }
      }
    }

    final String sMain = aMainOut[0];
    return new WizardPlan (aErrors,
                           aWarnings,
                           aInfos,
                           aItems,
                           sVesXml,
                           aErrors.isEmpty () ? aResBytes : null,
                           sMain,
                           aCandidates,
                           aSuggestion);
  }

  /**
   * Check the input and show what would be written. Nothing is written. This method never throws.
   *
   * @param aRequest
   *        The input. May not be <code>null</code>.
   * @return The plan. Never <code>null</code>.
   */
  @NonNull
  public WizardPlan plan (@NonNull final SchematronWizardRequest aRequest)
  {
    ValueEnforcer.notNull (aRequest, "Request");
    try
    {
      return m_aRegistry.withReadAccess (aRequest.getRepositoryID (), aEntry -> _plan (aEntry, aRequest));
    }
    catch (final RepositoryAccessException ex)
    {
      return WizardSupport.createErrorPlan (ex.getMessage ());
    }
    catch (final RuntimeException ex)
    {
      LOGGER.error ("Unexpected error in the Schematron wizard check: " +
                    ex.getClass ().getName () +
                    " - " +
                    ex.getMessage ());
      return WizardSupport.createErrorPlan ("An unexpected error occurred");
    }
  }

  /**
   * Write the resource and the VES. The input is checked again first, under the write lock of the
   * repository that is held until the VES is written. This method never throws. Every attempt is
   * audited, with the hash of the uploaded file, the mode, the engine and the version of
   * ph-schematron.
   *
   * @param aRequest
   *        The input. May not be <code>null</code>.
   * @param bConfirmOverwrite
   *        <code>true</code> if the user confirmed that an existing SNAPSHOT artefact is
   *        overwritten. Without it such a plan is refused.
   * @return The result. Never <code>null</code>.
   */
  @NonNull
  public WizardResult commit (@NonNull final SchematronWizardRequest aRequest, final boolean bConfirmOverwrite)
  {
    ValueEnforcer.notNull (aRequest, "Request");
    WizardResult aResult;
    try
    {
      aResult = m_aRegistry.withWriteAccess (aRequest.getRepositoryID (),
                                             m_nLockTimeoutMillis,
                                             aEntry -> WizardSupport.commitPlan (m_aUploadService,
                                                                                 aEntry,
                                                                                 _plan (aEntry, aRequest),
                                                                                 bConfirmOverwrite,
                                                                                 "The resource and the VES are in the repository"));
    }
    catch (final RepositoryAccessException ex)
    {
      aResult = new WizardResult (EWizardOutcome.REFUSED,
                                  ex.getMessage () + " - nothing was written",
                                  WizardSupport.createErrorPlan (ex.getMessage ()),
                                  new CommonsArrayList <> ());
    }
    catch (final RuntimeException ex)
    {
      LOGGER.error ("Unexpected error in the Schematron wizard commit: " +
                    ex.getClass ().getName () +
                    " - " +
                    ex.getMessage ());
      aResult = new WizardResult (EWizardOutcome.FAILED,
                                  "An unexpected error occurred",
                                  WizardSupport.createErrorPlan ("An unexpected error occurred"),
                                  new CommonsArrayList <> ());
    }
    WizardSupport.audit (AUDIT_ACTION,
                         aRequest.getRepositoryID (),
                         aResult,
                         "input-sha256=" + UploadHelper.getSha256Hex (aRequest.getContent ()),
                         "mode=" + aRequest.getMode ().getID (),
                         "engine=" + (aRequest.isXsltInput () ? "" : aRequest.getEngine ().getID ()),
                         "ph-schematron=" + getSchematronVersion ());
    return aResult;
  }

  /**
   * Suggest the next version of an artefact in a repository.
   *
   * @param sRepositoryID
   *        The repository ID. May be <code>null</code>.
   * @param sGroupID
   *        The group ID. May be <code>null</code>.
   * @param sArtifactID
   *        The artifact ID. May be <code>null</code>.
   * @return <code>null</code> if the repository or the artifact is not known.
   */
  @Nullable
  public VersionSuggestion suggestVersion (@Nullable final String sRepositoryID,
                                           @Nullable final String sGroupID,
                                           @Nullable final String sArtifactID)
  {
    return WizardSupport.suggestVersion (m_aRegistry, sRepositoryID, sGroupID, sArtifactID);
  }

  /**
   * Read the values of an existing VES to prefill the form. Only a VES with exactly one Schematron
   * section (no XSD, no EDIFACT) in the selected repository can be used. This method never throws.
   *
   * @param sRepositoryID
   *        The repository ID. May be <code>null</code>.
   * @param sVesCoordinate
   *        The VES as <code>groupID:artifactID:version</code>. May be <code>null</code>.
   * @return Never <code>null</code>
   */
  @NonNull
  public WizardPrefill loadPrefill (@Nullable final String sRepositoryID, @Nullable final String sVesCoordinate)
  {
    final DVRCoordinate aCoord;
    try
    {
      aCoord = UploadHelper.parseStaticCoordinate (sVesCoordinate);
    }
    catch (final IllegalArgumentException ex)
    {
      return WizardPrefill.createError ("The VES coordinate is invalid: " + ex.getMessage ());
    }

    try
    {
      return m_aRegistry.withReadAccess (sRepositoryID, aEntry -> {
        final IRepoStorageReadItem aItem = aEntry.getStorage ()
                                                 .getRepoStorage ()
                                                 .read (RepoStorageKeyOfArtefact.of (aCoord,
                                                                                     VESLoader.FILE_EXT_VES));
        if (aItem == null)
          return WizardPrefill.createError ("The repository '" +
                                            aEntry.getID () +
                                            "' contains no VES '" +
                                            aCoord.getAsSingleID () +
                                            "'");
        final VesType aVes;
        final ErrorList aReadErrors = new ErrorList ();
        try (final InputStream aIS = aItem.getContent ().getBufferedInputStream ())
        {
          final VES1Marshaller aMarshaller = new VES1Marshaller ();
          aMarshaller.readExceptionCallbacks ().removeAll ();
          aVes = aMarshaller.setCollectErrors (aReadErrors).read (aIS);
        }
        catch (final IOException ex)
        {
          return WizardPrefill.createError ("The VES could not be read");
        }
        if (aVes == null)
          return WizardPrefill.createError ("The VES '" + aCoord.getAsSingleID () + "' is not a valid VES");
        if (aVes.getSchematronCount () != 1)
          return WizardPrefill.createError ("The VES '" +
                                            aCoord.getAsSingleID () +
                                            "' has " +
                                            aVes.getSchematronCount () +
                                            " Schematron sections - only a VES with exactly one Schematron section can be used for this wizard");
        final VesSchematronType aSch = aVes.getSchematronAtIndex (0);
        final VesResourceType aRes = aSch.getResource ();
        if (!aVes.getGroupId ().equals (aRes.getGroupId ()))
          return WizardPrefill.createError ("The resource of the VES '" +
                                            aCoord.getAsSingleID () +
                                            "' is in a different group - the wizard needs the VES and the resource in the same group");

        String sRequires = null;
        if (aVes.getRequires () != null)
          sRequires = aVes.getRequires ().getGroupId () +
                      ":" +
                      aVes.getRequires ().getArtifactId () +
                      ":" +
                      aVes.getRequires ().getVersion ();
        final VesLicenseType aLicense = aVes.hasLicenseEntries () ? aVes.getLicenseAtIndex (0) : null;
        return new WizardPrefill (null,
                                  aVes.getGroupId (),
                                  aVes.getArtifactId (),
                                  aVes.getVersion (),
                                  aVes.getName (),
                                  aVes.getReleased () == null ? null : aVes.getReleased ().toLocalDate ().toString (),
                                  aLicense == null ? null : aLicense.getSpdxid (),
                                  aLicense == null ? null : aLicense.getValue (),
                                  sRequires,
                                  aRes.getArtifactId (),
                                  null,
                                  aRes.getType (),
                                  aSch.getEngine ());
      });
    }
    catch (final RepositoryAccessException ex)
    {
      return WizardPrefill.createError (ex.getMessage ());
    }
    catch (final RuntimeException ex)
    {
      LOGGER.warn ("Failed to read the VES for the prefill: " + ex.getClass ().getName () + " - " + ex.getMessage ());
      return WizardPrefill.createError ("The VES could not be read");
    }
  }
}
