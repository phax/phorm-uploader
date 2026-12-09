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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.helger.base.io.nonblocking.NonBlockingByteArrayInputStream;
import com.helger.config.ConfigFactory;
import com.helger.diagnostics.error.list.ErrorList;
import com.helger.diver.api.coord.DVRCoordinate;
import com.helger.diver.repo.RepoStorageKeyOfArtefact;
import com.helger.phive.ves.model.v1.VES1Marshaller;
import com.helger.phive.ves.v10.VesType;
import com.helger.photon.audit.AbstractAuditor;
import com.helger.photon.audit.AuditHelper;
import com.helger.photon.audit.IAuditItem;
import com.helger.photon.audit.IAuditor;
import com.helger.scuba.api.spi.IUploadContainerContext;
import com.helger.scuba.validator.UploadContentValidator;
import com.helger.text.util.TextHelper;

/**
 * Test class for class {@link XsdWizardService} on a temporary copy of the example repository.
 *
 * @author Philip Helger
 */
public final class XsdWizardServiceTest
{
  private static final String REPO = "rw";
  private static final long MAX_SIZE = 1_000_000;
  private static final long LOCK_TIMEOUT = 5_000;
  private static final long ZIP_MAX_UNZIPPED = 1_000_000;
  private static final int ZIP_MAX_ENTRIES = 100;

  private static final String NS = "urn:example:wizard:1.0";

  @TempDir
  private Path m_aTempDir;

  private Path m_aRepoDir;
  private RepositoryRegistry m_aRegistry;
  private XsdWizardService m_aService;
  private byte [] m_aXSD;
  private IAuditor m_aOldAuditor;
  private final List <IAuditItem> m_aAuditItems = new ArrayList <> ();

  @BeforeEach
  public void setUp () throws IOException
  {
    m_aRepoDir = m_aTempDir.resolve ("repo");
    TestRepositories.copyExampleRepository (m_aRepoDir);
    m_aRegistry = _createRegistry (REPO, m_aRepoDir, true);
    m_aService = _createService (m_aRegistry, ZIP_MAX_UNZIPPED, ZIP_MAX_ENTRIES);
    m_aXSD = Files.readAllBytes (m_aRepoDir.resolve ("com/example/order-xsd/1/order-xsd-1.xsd"));

    m_aOldAuditor = AuditHelper.getAuditor ();
    AuditHelper.setAuditor (new AbstractAuditor (() -> "test-user")
    {
      @Override
      protected void handleAuditItem (final IAuditItem aAuditItem)
      {
        synchronized (m_aAuditItems)
        {
          m_aAuditItems.add (aAuditItem);
        }
      }
    });
  }

  @AfterEach
  public void tearDown () throws Exception
  {
    AuditHelper.setAuditor (m_aOldAuditor);
    m_aRegistry.onBeforeDestroy (null);
  }

  private RepositoryRegistry _createRegistry (final String sID,
                                              final Path aDir,
                                              final boolean bWritable) throws IOException
  {
    final Path aConfig = m_aTempDir.resolve ("repositories-" + sID + ".xml");
    TestRepositories.writeConfig (aConfig, sID, aDir, bWritable);
    return new RepositoryRegistry (RepositoryLoader.load (aConfig.toString (), ConfigFactory.getDefaultConfig ()),
                                   () -> RepositoryLoader.load (aConfig.toString (),
                                                                ConfigFactory.getDefaultConfig ()));
  }

  private static XsdWizardService _createService (final RepositoryRegistry aRegistry,
                                                  final long nZipMaxUnzipped,
                                                  final int nZipMaxEntries)
  {
    return new XsdWizardService (aRegistry,
                                 new UploadService (aRegistry, MAX_SIZE, LOCK_TIMEOUT),
                                 LOCK_TIMEOUT,
                                 nZipMaxUnzipped,
                                 nZipMaxEntries);
  }

  private static String _schema (final String sBody)
  {
    return "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n" +
           "<xs:schema xmlns:xs=\"http://www.w3.org/2001/XMLSchema\" xmlns=\"" +
           NS +
           "\" targetNamespace=\"" +
           NS +
           "\" elementFormDefault=\"qualified\">\n" +
           sBody +
           "</xs:schema>\n";
  }

  private static byte [] _zip (final String... aNamesAndContents) throws IOException
  {
    final ByteArrayOutputStream aBAOS = new ByteArrayOutputStream ();
    try (final ZipOutputStream aZOS = new ZipOutputStream (aBAOS))
    {
      for (int i = 0; i < aNamesAndContents.length; i += 2)
      {
        // A fixed time, otherwise the same ZIP differs if created in two different seconds
        final ZipEntry aEntry = new ZipEntry (aNamesAndContents[i]);
        aEntry.setTime (1_767_225_600_000L);
        aZOS.putNextEntry (aEntry);
        aZOS.write (aNamesAndContents[i + 1].getBytes (StandardCharsets.UTF_8));
        aZOS.closeEntry ();
      }
    }
    return aBAOS.toByteArray ();
  }

  /** A ZIP with a main XSD that includes one in a sub directory, which includes one above */
  private static byte [] _validZip () throws IOException
  {
    return _zip ("main.xsd",
                 _schema ("<xs:include schemaLocation=\"types/common.xsd\"/>\n<xs:element name=\"root\" type=\"RootType\"/>\n"),
                 "types/common.xsd",
                 _schema ("<xs:include schemaLocation=\"../base.xsd\"/>\n<xs:complexType name=\"RootType\"><xs:sequence><xs:element name=\"id\" type=\"IDType\"/></xs:sequence></xs:complexType>\n"),
                 "base.xsd",
                 _schema ("<xs:simpleType name=\"IDType\"><xs:restriction base=\"xs:string\"/></xs:simpleType>\n"));
  }

  private XsdWizardRequest _request (final String sArtifact,
                                     final String sVersion,
                                     final String sFileName,
                                     final byte [] aContent)
  {
    return new XsdWizardRequest (REPO,
                                 "com.example",
                                 sArtifact,
                                 sVersion,
                                 "Wizard " + sArtifact,
                                 null,
                                 null,
                                 null,
                                 null,
                                 null,
                                 null,
                                 null,
                                 sFileName,
                                 aContent);
  }

  private XsdWizardRequest _requestWithMain (final String sArtifact,
                                             final String sVersion,
                                             final byte [] aZip,
                                             final String sMain)
  {
    return new XsdWizardRequest (REPO,
                                 "com.example",
                                 sArtifact,
                                 sVersion,
                                 "Wizard " + sArtifact,
                                 null,
                                 null,
                                 null,
                                 null,
                                 null,
                                 null,
                                 sMain,
                                 "x.zip",
                                 aZip);
  }

  private byte [] _read (final String sCoordinate, final String sExt)
  {
    final DVRCoordinate aCoord = DVRCoordinate.parseOrNull (sCoordinate);
    assertNotNull (aCoord);
    try
    {
      return m_aRegistry.withReadAccess (REPO, aEntry -> {
        final var aItem = aEntry.getStorage ().getRepoStorage ().read (RepoStorageKeyOfArtefact.of (aCoord, sExt));
        if (aItem == null)
          return null;
        try (final InputStream aIS = aItem.getContent ().getInputStream ())
        {
          return aIS.readAllBytes ();
        }
        catch (final IOException ex)
        {
          throw new IllegalStateException (ex);
        }
      });
    }
    catch (final RepositoryAccessException ex)
    {
      throw new IllegalStateException (ex);
    }
  }

  private boolean _exists (final String sCoordinate, final String sExt)
  {
    return _read (sCoordinate, sExt) != null;
  }

  private static VesType _parseVES (final byte [] aBytes)
  {
    final VesType ret = new VES1Marshaller ().read (new ByteArrayInputStream (aBytes));
    assertNotNull (ret);
    return ret;
  }

  private static String _errors (final WizardPlan aPlan)
  {
    return aPlan.getAllErrors ().toString ();
  }

  @Test
  public void testPlanSingleXsdWritesNothing ()
  {
    final WizardPlan aPlan = m_aService.plan (_request ("invoice", "1.0.0", "my.xsd", m_aXSD));
    assertTrue (aPlan.isOK (), _errors (aPlan));
    assertEquals (2, aPlan.getAllItems ().size ());
    // Resource first, VES last
    assertFalse (aPlan.getAllItems ().get (0).isVES ());
    assertEquals ("com.example:invoice-xsd:1", aPlan.getAllItems ().get (0).getCoordinate ());
    assertEquals (".xsd", aPlan.getAllItems ().get (0).getFileExt ());
    assertTrue (aPlan.getAllItems ().get (1).isVES ());
    assertEquals (".ves", aPlan.getAllItems ().get (1).getFileExt ());
    for (final WizardPlanItem aItem : aPlan.getAllItems ())
      assertEquals (EWizardItemState.NEW, aItem.getState ());
    assertFalse (aPlan.isOverwriteConfirmationNeeded ());
    assertFalse (aPlan.isNothingToDo ());
    assertNotNull (aPlan.getVesXml ());
    assertTrue (aPlan.getVesXml ().contains ("<type>xsd</type>"));
    assertFalse (aPlan.getVesXml ().contains ("<main>"));

    // Nothing was written
    assertFalse (_exists ("com.example:invoice-xsd:1.0.0", ".xsd"));
    assertFalse (_exists ("com.example:invoice:1.0.0", ".ves"));
    assertFalse (Files.exists (m_aRepoDir.resolve ("com/example/invoice")));
    assertFalse (Files.exists (m_aRepoDir.resolve ("com/example/invoice-xsd")));
    synchronized (m_aAuditItems)
    {
      assertTrue (m_aAuditItems.isEmpty ());
    }
  }

  @Test
  public void testGeneratedVESEqualsHandWrittenPattern ()
  {
    // Same coordinates as the example VES "order" - only that the VES exists already
    final XsdWizardRequest aRequest = new XsdWizardRequest (REPO,
                                                            "com.example",
                                                            "order",
                                                            "1.0.0",
                                                            "Example Order - XML Schema only",
                                                            null,
                                                            null,
                                                            null,
                                                            null,
                                                            null,
                                                            null,
                                                            null,
                                                            "order.xsd",
                                                            m_aXSD);
    final WizardPlan aPlan = m_aService.plan (aRequest);
    assertNotNull (aPlan.getVesXml ());

    final VesType aGenerated = _parseVES (aPlan.getVesXml ().getBytes (StandardCharsets.UTF_8));
    final VesType aHandWritten = _parseVES (_read ("com.example:order:1.0.0", ".ves"));
    // Compared via the model, not bytes (the hand-written file has a license header comment)
    assertEquals (aHandWritten, aGenerated);

    // The resource is the same file; the VES differs in bytes only - the WORM policy applies
    assertEquals (EWizardItemState.IDENTICAL, aPlan.getAllItems ().get (0).getState ());
    assertEquals (EWizardItemState.CONFLICT, aPlan.getAllItems ().get (1).getState ());
    assertFalse (aPlan.isOK ());
  }

  @Test
  public void testCommitSingleXsd ()
  {
    final XsdWizardRequest aRequest = _request ("invoice", "1.0.0", "my.xsd", m_aXSD);
    final WizardPlan aPlan = m_aService.plan (aRequest);
    final WizardResult aResult = m_aService.commit (aRequest, false);
    assertEquals (EWizardOutcome.COMPLETED, aResult.getOutcome (), aResult.getMessage ());
    assertEquals (2, aResult.getAllSteps ().size ());
    assertEquals (EWizardStepState.DONE, aResult.getAllSteps ().get (0).getState ());
    assertEquals (EWizardStepState.DONE, aResult.getAllSteps ().get (1).getState ());

    assertArrayEqualsBytes (m_aXSD, _read ("com.example:invoice-xsd:1.0.0", ".xsd"));
    final byte [] aVes = _read ("com.example:invoice:1.0.0", ".ves");
    assertNotNull (aVes);
    // What was checked is what was written
    assertEquals (aPlan.getVesXml (), new String (aVes, StandardCharsets.UTF_8));
    assertTrue (_exists ("com.example:invoice-xsd:1.0.0", ".xsd.sha256") ||
                Files.exists (m_aRepoDir.resolve ("com/example/invoice-xsd/1/invoice-xsd-1.xsd.sha256")));

    // The stored VES passes the VES content validator of the repository (resource is there now)
    try
    {
      m_aRegistry.withReadAccess (REPO, aEntry -> {
        try
        {
          final ErrorList aErrors = new ErrorList ();
          assertTrue (new UploadContentValidator (aEntry.getStorage ().getRepoStorage ()).validateContent ("",
                                                                                                           ".ves",
                                                                                                           new NonBlockingByteArrayInputStream (aVes),
                                                                                                           (IUploadContainerContext) null,
                                                                                                           aErrors),
                      aErrors.toString ());
          return null;
        }
        catch (final IOException ex)
        {
          throw new IllegalStateException (ex);
        }
      });
    }
    catch (final RepositoryAccessException ex)
    {
      throw new IllegalStateException (ex);
    }

    // Both uploads and the wizard are audited
    synchronized (m_aAuditItems)
    {
      assertEquals (3, m_aAuditItems.size (), m_aAuditItems.toString ());
      assertTrue (m_aAuditItems.get (0).getAction ().contains ("upload"));
      assertTrue (m_aAuditItems.get (1).getAction ().contains ("upload"));
      assertTrue (m_aAuditItems.get (2).getAction ().contains (XsdWizardService.AUDIT_ACTION));
      assertTrue (m_aAuditItems.get (2).getAction ().contains ("COMPLETED"));
    }
  }

  private static void assertArrayEqualsBytes (final byte [] aExpected, final byte [] aActual)
  {
    org.junit.jupiter.api.Assertions.assertArrayEquals (aExpected, aActual);
  }

  @Test
  public void testRerunIsIdempotent ()
  {
    final XsdWizardRequest aRequest = _request ("invoice", "1.0.0", "my.xsd", m_aXSD);
    assertEquals (EWizardOutcome.COMPLETED, m_aService.commit (aRequest, false).getOutcome ());

    final WizardPlan aPlan = m_aService.plan (aRequest);
    assertTrue (aPlan.isOK (), _errors (aPlan));
    assertTrue (aPlan.isNothingToDo ());

    final WizardResult aResult = m_aService.commit (aRequest, false);
    assertEquals (EWizardOutcome.COMPLETED, aResult.getOutcome (), aResult.getMessage ());
    assertEquals (EWizardStepState.ALREADY_PRESENT, aResult.getAllSteps ().get (0).getState ());
    assertEquals (EWizardStepState.ALREADY_PRESENT, aResult.getAllSteps ().get (1).getState ());
  }

  @Test
  public void testRerunAfterPartialCommitCompletes ()
  {
    // Only the resource is there, as after a failed commit
    final UploadService aUpload = new UploadService (m_aRegistry, MAX_SIZE, LOCK_TIMEOUT);
    final UploadResult aRes = aUpload.upload (new UploadRequest (REPO,
                                                                 "com.example:invoice-xsd:1.0.0",
                                                                 "a.xsd",
                                                                 m_aXSD.length,
                                                                 () -> m_aXSD,
                                                                 null,
                                                                 false));
    assertEquals (EUploadOutcome.UPLOADED, aRes.getOutcome ());
    assertFalse (_exists ("com.example:invoice:1.0.0", ".ves"));

    final XsdWizardRequest aRequest = _request ("invoice", "1.0.0", "my.xsd", m_aXSD);
    final WizardPlan aPlan = m_aService.plan (aRequest);
    assertTrue (aPlan.isOK (), _errors (aPlan));
    assertEquals (EWizardItemState.IDENTICAL, aPlan.getAllItems ().get (0).getState ());
    assertEquals (EWizardItemState.NEW, aPlan.getAllItems ().get (1).getState ());

    final WizardResult aResult = m_aService.commit (aRequest, false);
    assertEquals (EWizardOutcome.COMPLETED, aResult.getOutcome (), aResult.getMessage ());
    assertEquals (EWizardStepState.ALREADY_PRESENT, aResult.getAllSteps ().get (0).getState ());
    assertEquals (EWizardStepState.DONE, aResult.getAllSteps ().get (1).getState ());
    assertTrue (_exists ("com.example:invoice:1.0.0", ".ves"));
  }

  @Test
  public void testWormRefusesDifferentContentOfRelease ()
  {
    final XsdWizardRequest aFirst = _request ("invoice", "1.0.0", "my.xsd", m_aXSD);
    assertEquals (EWizardOutcome.COMPLETED, m_aService.commit (aFirst, false).getOutcome ());
    final byte [] aVesBefore = _read ("com.example:invoice:1.0.0", ".ves");

    final byte [] aOther = new String (m_aXSD, StandardCharsets.UTF_8).replace ("</xs:schema>",
                                                                                "<!-- other --></xs:schema>")
                                                                      .getBytes (StandardCharsets.UTF_8);
    final XsdWizardRequest aSecond = _request ("invoice", "1.0.0", "my.xsd", aOther);
    final WizardPlan aPlan = m_aService.plan (aSecond);
    assertFalse (aPlan.isOK ());
    assertEquals (EWizardItemState.CONFLICT, aPlan.getAllItems ().get (0).getState ());
    assertTrue (aPlan.getAllErrors ().toString ().contains ("cannot be overwritten"));

    // Also with a confirmation
    final WizardResult aResult = m_aService.commit (aSecond, true);
    assertEquals (EWizardOutcome.REFUSED, aResult.getOutcome ());
    assertArrayEqualsBytes (m_aXSD, _read ("com.example:invoice-xsd:1.0.0", ".xsd"));
    assertArrayEqualsBytes (aVesBefore, _read ("com.example:invoice:1.0.0", ".ves"));
  }

  @Test
  public void testSnapshotOverwriteNeedsConfirmation ()
  {
    final XsdWizardRequest aFirst = _request ("invoice", "1.0.0-SNAPSHOT", "my.xsd", m_aXSD);
    assertEquals (EWizardOutcome.COMPLETED, m_aService.commit (aFirst, false).getOutcome ());

    final byte [] aOther = new String (m_aXSD, StandardCharsets.UTF_8).replace ("</xs:schema>",
                                                                                "<!-- other --></xs:schema>")
                                                                      .getBytes (StandardCharsets.UTF_8);
    final XsdWizardRequest aSecond = _request ("invoice", "1.0.0-SNAPSHOT", "my.xsd", aOther);
    final WizardPlan aPlan = m_aService.plan (aSecond);
    assertTrue (aPlan.isOK (), _errors (aPlan));
    assertEquals (EWizardItemState.OVERWRITE, aPlan.getAllItems ().get (0).getState ());
    assertTrue (aPlan.isOverwriteConfirmationNeeded ());

    final WizardResult aRefused = m_aService.commit (aSecond, false);
    assertEquals (EWizardOutcome.REFUSED, aRefused.getOutcome ());
    assertArrayEqualsBytes (m_aXSD, _read ("com.example:invoice-xsd:1.0.0-SNAPSHOT", ".xsd"));

    final WizardResult aResult = m_aService.commit (aSecond, true);
    assertEquals (EWizardOutcome.COMPLETED, aResult.getOutcome (), aResult.getMessage ());
    assertArrayEqualsBytes (aOther, _read ("com.example:invoice-xsd:1.0.0-SNAPSHOT", ".xsd"));
  }

  @Test
  public void testZipWithIncludes () throws IOException
  {
    final byte [] aZip = _validZip ();
    final XsdWizardRequest aRequest = _requestWithMain ("zipped", "1.0.0", aZip, "main.xsd");
    final WizardPlan aPlan = m_aService.plan (aRequest);
    assertTrue (aPlan.isOK (), _errors (aPlan));
    assertEquals ("main.xsd", aPlan.getMain ());
    assertEquals (3, aPlan.getAllMainCandidates ().size ());
    assertEquals (".zip", aPlan.getAllItems ().get (0).getFileExt ());
    assertTrue (aPlan.getVesXml ().contains ("<type>zip</type>"));
    assertTrue (aPlan.getVesXml ().contains ("<main>main.xsd</main>"));

    final WizardResult aResult = m_aService.commit (aRequest, false);
    assertEquals (EWizardOutcome.COMPLETED, aResult.getOutcome (), aResult.getMessage ());
    // The ZIP is stored as uploaded
    assertArrayEqualsBytes (aZip, _read ("com.example:zipped-xsd:1.0.0", ".zip"));
    final VesType aVes = _parseVES (_read ("com.example:zipped:1.0.0", ".ves"));
    assertEquals ("zip", aVes.getXsd ().getResource ().getType ());
    assertEquals ("main.xsd", aVes.getXsd ().getMain ());
  }

  @Test
  public void testZipIgnoresTheMacOSFolder () throws IOException
  {
    // macOS adds resource forks with the name and extension of the real file
    final byte [] aZip = _zip ("only/schema.xsd",
                               _schema ("<xs:element name=\"root\" type=\"xs:string\"/>\n"),
                               "__MACOSX/only/._schema.xsd",
                               "not an XML Schema",
                               "__MACOSX/._other.xsd",
                               "not an XML Schema");
    final WizardPlan aPlan = m_aService.plan (_requestWithMain ("zipped", "1.0.0", aZip, null));
    assertTrue (aPlan.isOK (), _errors (aPlan));
    // The only real XML Schema is used, without asking for the main one
    assertEquals ("only/schema.xsd", aPlan.getMain ());
    assertFalse (aPlan.getAllWarnings ().toString ().contains ("__MACOSX"), aPlan.getAllWarnings ().toString ());
  }

  @Test
  public void testZipWithoutMainAsksForIt () throws IOException
  {
    final WizardPlan aPlan = m_aService.plan (_requestWithMain ("zipped", "1.0.0", _validZip (), null));
    assertFalse (aPlan.isOK ());
    assertTrue (aPlan.getAllErrors ().toString ().contains ("select the main XML Schema"), _errors (aPlan));
    // The entries are offered for the selection, as paths that can be used as main
    assertEquals (3, aPlan.getAllMainCandidates ().size ());
    assertTrue (aPlan.getAllMainCandidates ().contains ("main.xsd"), aPlan.getAllMainCandidates ().toString ());
    assertTrue (aPlan.getAllMainCandidates ().contains ("types/common.xsd"), aPlan.getAllMainCandidates ().toString ());
  }

  @Test
  public void testZipWithSingleXsdUsesItAsMain () throws IOException
  {
    final byte [] aZip = _zip ("only/schema.xsd", _schema ("<xs:element name=\"root\" type=\"xs:string\"/>\n"));
    final WizardPlan aPlan = m_aService.plan (_requestWithMain ("zipped", "1.0.0", aZip, null));
    assertTrue (aPlan.isOK (), _errors (aPlan));
    assertEquals ("only/schema.xsd", aPlan.getMain ());
    assertTrue (aPlan.getVesXml ().contains ("<main>only/schema.xsd</main>"));
  }

  @Test
  public void testZipWithWrongMain () throws IOException
  {
    final WizardPlan aPlan = m_aService.plan (_requestWithMain ("zipped", "1.0.0", _validZip (), "nope.xsd"));
    assertFalse (aPlan.isOK ());
    assertTrue (aPlan.getAllErrors ().toString ().contains ("does not contain the main XML Schema"), _errors (aPlan));
  }

  @Test
  public void testZipWithMissingInclude () throws IOException
  {
    final byte [] aZip = _zip ("main.xsd", _schema ("<xs:include schemaLocation=\"missing.xsd\"/>\n"));
    final WizardPlan aPlan = m_aService.plan (_requestWithMain ("zipped", "1.0.0", aZip, "main.xsd"));
    assertFalse (aPlan.isOK ());
    assertTrue (aPlan.getAllErrors ().toString ().contains ("'missing.xsd' which is not contained in the ZIP"),
                _errors (aPlan));
    assertTrue (aPlan.getAllItems ().isEmpty ());
  }

  @Test
  public void testZipWithReferenceOutsideRefused () throws IOException
  {
    for (final String sLocation : new String [] { "http://example.com/x.xsd", "file:///etc/x.xsd", "/etc/x.xsd" })
    {
      final byte [] aZip = _zip ("main.xsd",
                                 _schema ("<xs:import namespace=\"urn:x\" schemaLocation=\"" + sLocation + "\"/>\n"));
      final WizardPlan aPlan = m_aService.plan (_requestWithMain ("zipped", "1.0.0", aZip, "main.xsd"));
      assertFalse (aPlan.isOK (), sLocation);
      assertTrue (aPlan.getAllErrors ().toString ().contains ("outside of the ZIP"), _errors (aPlan));
    }
  }

  @Test
  public void testZipLimits () throws IOException
  {
    final byte [] aZip = _validZip ();
    // Too few entries allowed
    WizardPlan aPlan = _createService (m_aRegistry, ZIP_MAX_UNZIPPED, 2).plan (_requestWithMain ("zipped",
                                                                                                 "1.0.0",
                                                                                                 aZip,
                                                                                                 "main.xsd"));
    assertFalse (aPlan.isOK ());
    assertFalse (aPlan.getAllErrors ().isEmpty ());
    // Too many bytes after unzipping
    aPlan = _createService (m_aRegistry, 50, ZIP_MAX_ENTRIES).plan (_requestWithMain ("zipped",
                                                                                      "1.0.0",
                                                                                      aZip,
                                                                                      "main.xsd"));
    assertFalse (aPlan.isOK ());
    assertFalse (aPlan.getAllErrors ().isEmpty ());
  }

  @Test
  public void testZipWithBrokenXsd () throws IOException
  {
    final byte [] aZip = _zip ("main.xsd", "<xs:schema xmlns:xs=\"http://www.w3.org/2001/XMLSchema\"><broken");
    final WizardPlan aPlan = m_aService.plan (_requestWithMain ("zipped", "1.0.0", aZip, "main.xsd"));
    assertFalse (aPlan.isOK ());
  }

  @Test
  public void testSchemaErrorInZipIsDetectedByThePhiveLoader () throws IOException
  {
    // Well-formed XSD, no reference problem, but the schema does not compile: only the loader of
    // phive (run on the repository with the pending resource) finds that
    final byte [] aZip = _zip ("main.xsd", _schema ("<xs:element name=\"root\" type=\"UndefinedType\"/>\n"));
    final WizardPlan aPlan = m_aService.plan (_requestWithMain ("zipped", "1.0.0", aZip, "main.xsd"));
    assertFalse (aPlan.isOK ());
    assertTrue (aPlan.getAllErrors ().toString ().contains ("generated VES"), _errors (aPlan));
    assertTrue (aPlan.getAllItems ().isEmpty ());
    assertEquals (EWizardOutcome.REFUSED,
                  m_aService.commit (_requestWithMain ("zipped", "1.0.0", aZip, "main.xsd"), false).getOutcome ());
    assertFalse (_exists ("com.example:zipped-xsd:1.0.0", ".zip"));
  }

  @Test
  public void testSingleXsdWithIncludeRefused ()
  {
    final byte [] aXsd = _schema ("<xs:include schemaLocation=\"other.xsd\"/>\n").getBytes (StandardCharsets.UTF_8);
    final WizardPlan aPlan = m_aService.plan (_request ("invoice", "1.0.0", "a.xsd", aXsd));
    assertFalse (aPlan.isOK ());
    assertTrue (aPlan.getAllErrors ().toString ().contains ("upload a ZIP"), _errors (aPlan));
  }

  @Test
  public void testSingleXsdWithNamespaceOnlyImportAllowed ()
  {
    final byte [] aXsd = _schema ("<xs:import namespace=\"urn:other\"/>\n<xs:element name=\"root\" type=\"xs:string\"/>\n").getBytes (StandardCharsets.UTF_8);
    final WizardPlan aPlan = m_aService.plan (_request ("invoice", "1.0.0", "a.xsd", aXsd));
    assertTrue (aPlan.isOK (), _errors (aPlan));
  }

  @Test
  public void testInvalidInput ()
  {
    // Not an XSD
    WizardPlan aPlan = m_aService.plan (_request ("invoice",
                                                  "1.0.0",
                                                  "a.xsd",
                                                  "<root/>".getBytes (StandardCharsets.UTF_8)));
    assertFalse (aPlan.isOK ());
    // Wrong file type
    aPlan = m_aService.plan (_request ("invoice", "1.0.0", "a.sch", m_aXSD));
    assertFalse (aPlan.isOK ());
    assertTrue (aPlan.getAllErrors ().toString ().contains (".xsd"), _errors (aPlan));
    // No file
    aPlan = m_aService.plan (_request ("invoice", "1.0.0", null, new byte [0]));
    assertFalse (aPlan.isOK ());
    // Missing values and invalid version
    aPlan = m_aService.plan (new XsdWizardRequest (REPO,
                                                   null,
                                                   null,
                                                   null,
                                                   null,
                                                   null,
                                                   null,
                                                   null,
                                                   null,
                                                   null,
                                                   null,
                                                   null,
                                                   "a.xsd",
                                                   m_aXSD));
    assertFalse (aPlan.isOK ());
    assertTrue (aPlan.getAllErrors ().size () >= 4, _errors (aPlan));
    aPlan = m_aService.plan (_request ("invoice", "latest", "a.xsd", m_aXSD));
    assertFalse (aPlan.isOK ());
    // Too large
    final XsdWizardService aSmall = new XsdWizardService (m_aRegistry,
                                                          new UploadService (m_aRegistry, 10, LOCK_TIMEOUT),
                                                          LOCK_TIMEOUT,
                                                          ZIP_MAX_UNZIPPED,
                                                          ZIP_MAX_ENTRIES);
    aPlan = aSmall.plan (_request ("invoice", "1.0.0", "a.xsd", m_aXSD));
    assertFalse (aPlan.isOK ());
    assertTrue (aPlan.getAllErrors ().toString ().contains ("at most"), _errors (aPlan));
    // Unknown repository
    aPlan = m_aService.plan (new XsdWizardRequest ("nope",
                                                   "com.example",
                                                   "i",
                                                   "1.0.0",
                                                   "n",
                                                   null,
                                                   null,
                                                   null,
                                                   null,
                                                   null,
                                                   null,
                                                   null,
                                                   "a.xsd",
                                                   m_aXSD));
    assertFalse (aPlan.isOK ());
    // Resource and VES with the same artifact ID
    aPlan = m_aService.plan (new XsdWizardRequest (REPO,
                                                   "com.example",
                                                   "same",
                                                   "1.0.0",
                                                   "n",
                                                   null,
                                                   null,
                                                   null,
                                                   null,
                                                   "same",
                                                   null,
                                                   null,
                                                   "a.xsd",
                                                   m_aXSD));
    assertFalse (aPlan.isOK ());
    // Nothing was written by any of that
    assertFalse (Files.exists (m_aRepoDir.resolve ("com/example/invoice")));
  }

  @Test
  public void testNotWritableRepository () throws Exception
  {
    final Path aDir = m_aTempDir.resolve ("ro");
    TestRepositories.copyExampleRepository (aDir);
    final RepositoryRegistry aRO = new RepositoryRegistry (RepositoryLoader.load (_writeRO (aDir).toString (),
                                                                                  ConfigFactory.getDefaultConfig ()),
                                                           () -> RepositoryLoader.load (_writeRO (aDir).toString (),
                                                                                        ConfigFactory.getDefaultConfig ()));
    try
    {
      final XsdWizardService aService = _createService (aRO, ZIP_MAX_UNZIPPED, ZIP_MAX_ENTRIES);
      final XsdWizardRequest aRequest = new XsdWizardRequest ("ro",
                                                              "com.example",
                                                              "invoice",
                                                              "1.0.0",
                                                              "n",
                                                              null,
                                                              null,
                                                              null,
                                                              null,
                                                              null,
                                                              null,
                                                              null,
                                                              "a.xsd",
                                                              m_aXSD);
      final WizardPlan aPlan = aService.plan (aRequest);
      assertFalse (aPlan.isOK ());
      assertTrue (aPlan.getAllErrors ().toString ().contains ("not writable"), _errors (aPlan));
      assertEquals (EWizardOutcome.REFUSED, aService.commit (aRequest, true).getOutcome ());
      assertFalse (Files.exists (aDir.resolve ("com/example/invoice")));
    }
    finally
    {
      aRO.onBeforeDestroy (null);
    }
  }

  private Path _writeRO (final Path aDir)
  {
    final Path aConfig = m_aTempDir.resolve ("repositories-ro.xml");
    try
    {
      TestRepositories.writeConfig (aConfig, "ro", aDir, false);
    }
    catch (final IOException ex)
    {
      throw new IllegalStateException (ex);
    }
    return aConfig;
  }

  @Test
  public void testRequiresOfSameRepository ()
  {
    final XsdWizardRequest aRequest = new XsdWizardRequest (REPO,
                                                            "com.example",
                                                            "order-strict",
                                                            "1.0.0",
                                                            "Strict",
                                                            "2026-11-30",
                                                            "Apache-2.0",
                                                            null,
                                                            "com.example:order:1.0.0",
                                                            null,
                                                            null,
                                                            null,
                                                            "a.xsd",
                                                            m_aXSD);
    final WizardPlan aPlan = m_aService.plan (aRequest);
    assertTrue (aPlan.isOK (), _errors (aPlan));
    final VesType aVes = _parseVES (aPlan.getVesXml ().getBytes (StandardCharsets.UTF_8));
    assertNotNull (aVes.getRequires ());
    assertEquals ("order", aVes.getRequires ().getArtifactId ());
    assertEquals ("1.0.0", aVes.getRequires ().getVersion ());
    assertEquals ("2026-11-30", aVes.getReleased ().toLocalDate ().toString ());
    assertEquals ("Apache-2.0", aVes.getLicenseAtIndex (0).getSpdxid ());
    assertEquals ("Apache License 2.0", aVes.getLicenseAtIndex (0).getValue ());

    assertEquals (EWizardOutcome.COMPLETED, m_aService.commit (aRequest, false).getOutcome ());
    assertTrue (_exists ("com.example:order-strict:1.0.0", ".ves"));
  }

  @Test
  public void testRequiresMustExistInRepository ()
  {
    // Not in the repository: e.g. a rule set built into phorm
    final XsdWizardRequest aRequest = new XsdWizardRequest (REPO,
                                                            "com.example",
                                                            "order-strict",
                                                            "1.0.0",
                                                            "Strict",
                                                            null,
                                                            null,
                                                            null,
                                                            "org.builtin:something:1.0.0",
                                                            null,
                                                            null,
                                                            null,
                                                            "a.xsd",
                                                            m_aXSD);
    final WizardPlan aPlan = m_aService.plan (aRequest);
    assertFalse (aPlan.isOK ());
    assertTrue (aPlan.getAllErrors ().toString ().contains ("does not exist in the repository"), _errors (aPlan));
    assertEquals (EWizardOutcome.REFUSED, m_aService.commit (aRequest, false).getOutcome ());
    assertFalse (_exists ("com.example:order-strict-xsd:1.0.0", ".xsd"));
  }

  @Test
  public void testInvalidLicenseAndDate ()
  {
    WizardPlan aPlan = m_aService.plan (new XsdWizardRequest (REPO,
                                                              "com.example",
                                                              "i",
                                                              "1.0.0",
                                                              "n",
                                                              null,
                                                              "No-Such-License",
                                                              null,
                                                              null,
                                                              null,
                                                              null,
                                                              null,
                                                              "a.xsd",
                                                              m_aXSD));
    assertFalse (aPlan.isOK ());
    aPlan = m_aService.plan (new XsdWizardRequest (REPO,
                                                   "com.example",
                                                   "i",
                                                   "1.0.0",
                                                   "n",
                                                   "30.11.2026",
                                                   null,
                                                   null,
                                                   null,
                                                   null,
                                                   null,
                                                   null,
                                                   "a.xsd",
                                                   m_aXSD));
    assertFalse (aPlan.isOK ());
    assertTrue (aPlan.getAllErrors ().toString ().contains ("yyyy-MM-dd"), _errors (aPlan));
  }

  @Test
  public void testVersionSuggestionFromRepository ()
  {
    final VersionSuggestion aSuggestion = m_aService.suggestVersion (REPO, "com.example", "order");
    assertNotNull (aSuggestion);
    assertEquals ("1.0.0", aSuggestion.getBase ());
    assertEquals ("2.0.0", aSuggestion.getNextMajor ());
    assertEquals ("1.1.0", aSuggestion.getNextMinor ());
    assertEquals ("1.0.1", aSuggestion.getNextMicro ());
    // The plan carries it as well
    final WizardPlan aPlan = m_aService.plan (_request ("order", "2.0.0", "a.xsd", m_aXSD));
    assertNotNull (aPlan.getVersionSuggestion ());
    assertEquals ("2.0.0", aPlan.getVersionSuggestion ().getNextMajor ());

    // Unknown artifact: first version
    final VersionSuggestion aNew = m_aService.suggestVersion (REPO, "com.example", "unknown");
    assertNotNull (aNew);
    assertNull (aNew.getBase ());
    assertEquals ("1.0.0", aNew.getNextMajor ());
    assertNull (aNew.getNextMinor ());
    assertNull (aNew.getNextMicro ());
    // Unknown repository
    assertNull (m_aService.suggestVersion ("nope", "com.example", "order"));
    assertNull (m_aService.suggestVersion (REPO, null, "order"));
  }

  private static RepositoryVersionInfo _version (final String sVersion, final boolean bSnapshot)
  {
    return new RepositoryVersionInfo (sVersion, "g:a:" + sVersion, OffsetDateTime.now (), bSnapshot, false, false);
  }

  @Test
  public void testVersionSuggestionIgnoresSnapshots ()
  {
    final VersionSuggestion aSuggestion = VersionSuggestion.create (List.of (_version ("1.2.0", false),
                                                                             _version ("1.10.3", false),
                                                                             _version ("1.2", false),
                                                                             _version ("2.0.0-SNAPSHOT", true)));
    assertEquals ("1.10.3", aSuggestion.getBase ());
    assertEquals ("2.0.0", aSuggestion.getNextMajor ());
    assertEquals ("1.11.0", aSuggestion.getNextMinor ());
    assertEquals ("1.10.4", aSuggestion.getNextMicro ());

    // Only a SNAPSHOT: no release yet
    final VersionSuggestion aOnlySnapshot = VersionSuggestion.create (List.of (_version ("1.0.0-SNAPSHOT", true)));
    assertNull (aOnlySnapshot.getBase ());
    assertEquals ("1.0.0", aOnlySnapshot.getNextMajor ());
  }

  @Test
  public void testPrefill ()
  {
    // A VES with an XSD
    WizardPrefill aPrefill = m_aService.loadPrefill (REPO, "com.example:order:1.0.0");
    assertTrue (aPrefill.isSuccess (), aPrefill.getError ());
    assertEquals ("com.example", aPrefill.getGroupID ());
    assertEquals ("order", aPrefill.getArtifactID ());
    assertEquals ("1.0.0", aPrefill.getVersion ());
    assertEquals ("Example Order - XML Schema only", aPrefill.getName ());
    assertEquals ("order-xsd", aPrefill.getResourceArtifactID ());
    assertNull (aPrefill.getRequires ());

    // A VES with Schematron cannot be used
    aPrefill = m_aService.loadPrefill (REPO, "com.example:order-rules:1.0.0");
    assertFalse (aPrefill.isSuccess ());
    assertTrue (aPrefill.getError ().contains ("no XSD"), aPrefill.getError ());

    // Missing, invalid, unknown repository
    assertFalse (m_aService.loadPrefill (REPO, "com.example:nope:1.0.0").isSuccess ());
    assertFalse (m_aService.loadPrefill (REPO, "nonsense").isSuccess ());
    assertFalse (m_aService.loadPrefill (REPO, null).isSuccess ());
    assertFalse (m_aService.loadPrefill ("nope", "com.example:order:1.0.0").isSuccess ());
  }

  @Test
  public void testPrefillOfGeneratedVESWithRequires ()
  {
    final XsdWizardRequest aRequest = new XsdWizardRequest (REPO,
                                                            "com.example",
                                                            "order-strict",
                                                            "1.0.0",
                                                            "Strict",
                                                            "2026-11-30",
                                                            "Apache-2.0",
                                                            null,
                                                            "com.example:order:1.0.0",
                                                            null,
                                                            null,
                                                            null,
                                                            "a.xsd",
                                                            m_aXSD);
    assertEquals (EWizardOutcome.COMPLETED, m_aService.commit (aRequest, false).getOutcome ());

    final WizardPrefill aPrefill = m_aService.loadPrefill (REPO, "com.example:order-strict:1.0.0");
    assertTrue (aPrefill.isSuccess (), aPrefill.getError ());
    assertEquals ("Strict", aPrefill.getName ());
    assertEquals ("2026-11-30", aPrefill.getReleased ());
    assertEquals ("Apache-2.0", aPrefill.getLicenseSpdxID ());
    assertEquals ("Apache License 2.0", aPrefill.getLicenseName ());
    assertEquals ("com.example:order:1.0.0", aPrefill.getRequires ());
    assertEquals ("order-strict-xsd", aPrefill.getResourceArtifactID ());
  }

  @Test
  public void testFingerprint ()
  {
    final XsdWizardRequest aA = _request ("invoice", "1.0.0", "my.xsd", m_aXSD);
    final XsdWizardRequest aB = _request ("invoice", "1.0.0", "my.xsd", m_aXSD.clone ());
    final XsdWizardRequest aC = _request ("invoice", "1.0.1", "my.xsd", m_aXSD);
    final XsdWizardRequest aD = _request ("invoice", "1.0.0", "my.xsd", _validXsdBytes ());
    assertEquals (aA.getFingerprint (), aB.getFingerprint ());
    assertNotEquals (aA.getFingerprint (), aC.getFingerprint ());
    assertNotEquals (aA.getFingerprint (), aD.getFingerprint ());
  }

  private static byte [] _validXsdBytes ()
  {
    return _schema ("<xs:element name=\"root\" type=\"xs:string\"/>\n").getBytes (StandardCharsets.UTF_8);
  }

  @Test
  public void testMessagesAreAvailableInGerman ()
  {
    final byte [] aXsd = _schema ("<xs:include schemaLocation=\"other.xsd\"/>\n").getBytes (StandardCharsets.UTF_8);
    final WizardPlan aPlan = m_aService.plan (_request ("invoice", "1.0.0", "a.xsd", aXsd));
    assertFalse (aPlan.isOK ());
    // English is the default and is used in the log
    assertTrue (aPlan.getAllErrors ().toString ().contains ("upload a ZIP"), _errors (aPlan));
    assertEquals (aPlan.getAllErrors (), aPlan.getAllErrors (Locale.UK));
    assertTrue (aPlan.getAllErrors (TextHelper.DE).toString ().contains ("laden Sie stattdessen eine ZIP-Datei hoch"),
                aPlan.getAllErrors (TextHelper.DE).toString ());

    // The result of a commit that is refused
    final WizardResult aResult = m_aService.commit (_request ("invoice", "1.0.0", "a.xsd", aXsd), false);
    assertEquals (EWizardOutcome.REFUSED, aResult.getOutcome ());
    assertEquals ("The checks failed - nothing was written", aResult.getMessage ());
    assertEquals ("Die Prüfungen sind fehlgeschlagen - es wurde nichts geschrieben",
                  aResult.getMessage (TextHelper.DE));
    assertEquals ("Refused - nothing was written", aResult.getOutcome ().getDisplayText ());
    assertEquals ("Abgelehnt - es wurde nichts geschrieben", aResult.getOutcome ().getDisplayText (TextHelper.DE));

    // The prefill
    final WizardPrefill aPrefill = m_aService.loadPrefill (REPO, "com.example:missing:1.0.0");
    assertFalse (aPrefill.isSuccess ());
    assertTrue (aPrefill.getError ().contains ("contains no VES 'com.example:missing:1'"), aPrefill.getError ());
    assertTrue (aPrefill.getError (TextHelper.DE).contains ("enthält kein VES 'com.example:missing:1'"),
                aPrefill.getError (TextHelper.DE));
  }
}
