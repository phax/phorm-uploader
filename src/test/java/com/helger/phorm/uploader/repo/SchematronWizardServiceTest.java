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

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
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
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.helger.collection.commons.ICommonsList;
import com.helger.config.ConfigFactory;
import com.helger.diver.api.coord.DVRCoordinate;
import com.helger.diver.repo.RepoStorageKeyOfArtefact;
import com.helger.io.resource.IReadableResource;
import com.helger.io.resource.inmemory.ReadableResourceByteArray;
import com.helger.phive.ves.model.v1.VES1Marshaller;
import com.helger.phive.ves.v10.VesType;
import com.helger.photon.audit.AbstractAuditor;
import com.helger.photon.audit.AuditHelper;
import com.helger.photon.audit.IAuditItem;
import com.helger.photon.audit.IAuditor;
import com.helger.schematron.api.xslt.AbstractSchematronXSLTBasedResource;
import com.helger.schematron.sch.SchematronResourceSCH;
import com.helger.schematron.schxslt.xslt2.SchematronResourceSchXslt_XSLT2;
import com.helger.schematron.schxslt2.xslt.SchematronResourceSchXslt2;
import com.helger.schematron.svrl.SVRLHelper;
import com.helger.schematron.svrl.jaxb.SchematronOutputType;
import com.helger.schematron.xslt.SchematronResourceXSLT;

/**
 * Test class for class {@link SchematronWizardService} on a temporary copy of the example
 * repository.
 *
 * @author Philip Helger
 */
public final class SchematronWizardServiceTest
{
  private static final String REPO = "rw";
  private static final long MAX_SIZE = 1_000_000;
  private static final long LOCK_TIMEOUT = 5_000;
  private static final long ZIP_MAX_UNZIPPED = 1_000_000;
  private static final int ZIP_MAX_ENTRIES = 100;

  private static final String SCH_NS = "http://purl.oclc.org/dsdl/schematron";
  private static final String ORDER_NS = "urn:example:order";

  /** A simple Schematron: an order needs an ID */
  private static final String SCH = "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n" +
                                    "<schema xmlns=\"" +
                                    SCH_NS +
                                    "\" queryBinding=\"xslt2\">\n" +
                                    "  <ns prefix=\"o\" uri=\"" +
                                    ORDER_NS +
                                    "\"/>\n" +
                                    "  <pattern>\n" +
                                    "    <rule context=\"/o:order\">\n" +
                                    "      <assert id=\"R1\" test=\"o:id\">An order needs an id</assert>\n" +
                                    "    </rule>\n" +
                                    "  </pattern>\n" +
                                    "</schema>\n";

  /** Includes a file and uses an abstract pattern */
  private static final String SCH_MAIN = "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n" +
                                         "<schema xmlns=\"" +
                                         SCH_NS +
                                         "\" queryBinding=\"xslt2\">\n" +
                                         "  <ns prefix=\"o\" uri=\"" +
                                         ORDER_NS +
                                         "\"/>\n" +
                                         "  <include href=\"rules/name.sch\"/>\n" +
                                         "  <pattern abstract=\"true\" id=\"required\">\n" +
                                         "    <rule context=\"$ctx\"><assert test=\"$cond\">A required value is missing</assert></rule>\n" +
                                         "  </pattern>\n" +
                                         "  <pattern is-a=\"required\" id=\"id-required\">\n" +
                                         "    <param name=\"ctx\" value=\"/o:order\"/>\n" +
                                         "    <param name=\"cond\" value=\"o:id\"/>\n" +
                                         "  </pattern>\n" +
                                         "</schema>\n";
  /** The same without the include: the name rule is inline */
  private static final String SCH_MAIN_NO_INCLUDE = SCH_MAIN.replace ("  <include href=\"rules/name.sch\"/>\n",
                                                                      "  <pattern id=\"name-required\"><rule context=\"/o:order\"><assert test=\"o:name\">An order needs a name</assert></rule></pattern>\n");
  private static final String SCH_INCLUDED = "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n" +
                                             "<pattern xmlns=\"" +
                                             SCH_NS +
                                             "\" id=\"name-required\">\n" +
                                             "  <rule context=\"/o:order\"><assert test=\"o:name\">An order needs a name</assert></rule>\n" +
                                             "</pattern>\n";

  private static final String XML_VALID = "<order xmlns=\"" + ORDER_NS + "\"><id>1</id><name>n</name></order>";
  private static final String XML_NO_ID = "<order xmlns=\"" + ORDER_NS + "\"><name>n</name></order>";
  private static final String XML_NO_NAME = "<order xmlns=\"" + ORDER_NS + "\"><id>1</id></order>";

  private static final String XSLT_NS = "http://www.w3.org/1999/XSL/Transform";
  private static final String XSLT = "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n" +
                                     "<xsl:stylesheet xmlns:xsl=\"" +
                                     XSLT_NS +
                                     "\" xmlns:svrl=\"http://purl.oclc.org/dsdl/svrl\" version=\"2.0\">\n" +
                                     "  <xsl:template match=\"/\"><svrl:schematron-output/></xsl:template>\n" +
                                     "</xsl:stylesheet>\n";

  @TempDir
  private Path m_aTempDir;

  private Path m_aRepoDir;
  private RepositoryRegistry m_aRegistry;
  private SchematronWizardService m_aService;
  private UploadService m_aUploadService;
  private IAuditor m_aOldAuditor;
  private final List <IAuditItem> m_aAuditItems = new ArrayList <> ();

  @BeforeEach
  public void setUp () throws IOException
  {
    m_aRepoDir = m_aTempDir.resolve ("repo");
    TestRepositories.copyExampleRepository (m_aRepoDir);
    final Path aConfig = m_aTempDir.resolve ("repositories.xml");
    TestRepositories.writeConfig (aConfig, REPO, m_aRepoDir, true);
    m_aRegistry = new RepositoryRegistry (RepositoryLoader.load (aConfig.toString (),
                                                                 ConfigFactory.getDefaultConfig ()),
                                          () -> RepositoryLoader.load (aConfig.toString (),
                                                                       ConfigFactory.getDefaultConfig ()));
    m_aUploadService = new UploadService (m_aRegistry, MAX_SIZE, LOCK_TIMEOUT);
    m_aService = new SchematronWizardService (m_aRegistry,
                                              m_aUploadService,
                                              LOCK_TIMEOUT,
                                              ZIP_MAX_UNZIPPED,
                                              ZIP_MAX_ENTRIES);

    m_aOldAuditor = AuditHelper.getAuditor ();
    AuditHelper.setAuditor (new AbstractAuditor ( () -> "test-user")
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

  private static byte [] _bytes (final String s)
  {
    return s.getBytes (StandardCharsets.UTF_8);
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
        aZOS.write (_bytes (aNamesAndContents[i + 1]));
        aZOS.closeEntry ();
      }
    }
    return aBAOS.toByteArray ();
  }

  /** Includes a file and uses an abstract pattern */
  private static byte [] _validZip () throws IOException
  {
    return _zip ("main.sch", SCH_MAIN, "rules/name.sch", SCH_INCLUDED);
  }

  /** Uses an abstract pattern, but no include */
  private static byte [] _zipWithAbstractPattern () throws IOException
  {
    return _zip ("main.sch", SCH_MAIN_NO_INCLUDE, "rules/unused.sch", SCH);
  }

  private SchematronWizardRequest _request (final ESchematronWizardMode eMode,
                                            final ESchematronWizardEngine eEngine,
                                            final String sArtifact,
                                            final String sVersion,
                                            final String sFileName,
                                            final byte [] aContent)
  {
    return _request (eMode, eEngine, sArtifact, sVersion, null, sFileName, aContent);
  }

  private SchematronWizardRequest _request (final ESchematronWizardMode eMode,
                                            final ESchematronWizardEngine eEngine,
                                            final String sArtifact,
                                            final String sVersion,
                                            final String sMain,
                                            final String sFileName,
                                            final byte [] aContent)
  {
    return new SchematronWizardRequest (eMode,
                                        eEngine,
                                        REPO,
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
                                        sFileName,
                                        aContent);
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

  private static boolean _hasError (final WizardPlan aPlan, final String sPart)
  {
    return aPlan.getAllErrors ().containsAny (x -> x.contains (sPart));
  }

  /** The tests of the failed assertions of a Schematron engine run */
  private static ICommonsList <String> _failed (final AbstractSchematronXSLTBasedResource <?> aEngine,
                                                final String sXml) throws Exception
  {
    final IReadableResource aXml = new ReadableResourceByteArray ("doc.xml", _bytes (sXml));
    final SchematronOutputType aSO = aEngine.applySchematronValidationToSVRL (aXml);
    assertNotNull (aSO);
    final ICommonsList <String> ret = SVRLHelper.getAllFailedAssertions (aSO).getAllMapped (x -> x.getTest ());
    ret.sort (null);
    return ret;
  }

  /** The engines cache the compiled result by the resource ID, so the ID depends on the content */
  private static AbstractSchematronXSLTBasedResource <?> _engine (final ESchematronWizardEngine eEngine,
                                                                  final byte [] aSch)
  {
    final IReadableResource aRes = new ReadableResourceByteArray ("rules-" + UploadHelper.getSha256Hex (aSch) + ".sch", aSch);
    return switch (eEngine)
    {
      case ISO -> SchematronResourceSCH.builder (aRes).xsltProcessor (SchematronWizardService.XSLT_PROCESSOR).build ();
      case SCHXSLT -> SchematronResourceSchXslt_XSLT2.builder (aRes)
                                                       .xsltProcessor (SchematronWizardService.XSLT_PROCESSOR)
                                                       .build ();
      case SCHXSLT2 -> SchematronResourceSchXslt2.builder (aRes).xsltProcessor (SchematronWizardService.XSLT_PROCESSOR).build ();
    };
  }

  private static AbstractSchematronXSLTBasedResource <?> _xsltEngine (final byte [] aXslt)
  {
    return SchematronResourceXSLT.builder (new ReadableResourceByteArray ("rules-" + UploadHelper.getSha256Hex (aXslt) + ".xslt", aXslt))
                                 .xsltProcessor (SchematronWizardService.XSLT_PROCESSOR)
                                 .build ();
  }

  @Test
  public void testPlanSchAsIsWritesNothing ()
  {
    final WizardPlan aPlan = m_aService.plan (_request (ESchematronWizardMode.AS_IS,
                                                        null,
                                                        "rules",
                                                        "1.0.0",
                                                        "my.sch",
                                                        _bytes (SCH)));
    assertTrue (aPlan.isOK (), _errors (aPlan));
    assertEquals (2, aPlan.getAllItems ().size ());
    assertFalse (aPlan.getAllItems ().get (0).isVES ());
    assertEquals ("com.example:rules-sch:1", aPlan.getAllItems ().get (0).getCoordinate ());
    assertEquals (".sch", aPlan.getAllItems ().get (0).getFileExt ());
    assertTrue (aPlan.getAllItems ().get (1).isVES ());
    assertNotNull (aPlan.getVesXml ());
    assertTrue (aPlan.getVesXml ().contains ("<type>sch</type>"));
    // The default engine
    assertTrue (aPlan.getVesXml ().contains ("<engine>schxslt2</engine>"), aPlan.getVesXml ());

    assertFalse (_exists ("com.example:rules-sch:1.0.0", ".sch"));
    assertFalse (_exists ("com.example:rules:1.0.0", ".ves"));
    assertFalse (Files.exists (m_aRepoDir.resolve ("com/example/rules")));
    synchronized (m_aAuditItems)
    {
      assertTrue (m_aAuditItems.isEmpty ());
    }
  }

  @Test
  public void testGeneratedVESEqualsHandWrittenPattern ()
  {
    // The example VES "order-rules": requires "order", an ISO Schematron, resource "order-sch"
    final byte [] aSch = _read ("com.example:order-sch:1.0.0", ".sch");
    assertNotNull (aSch);
    final SchematronWizardRequest aRequest = new SchematronWizardRequest (ESchematronWizardMode.AS_IS,
                                                                          ESchematronWizardEngine.ISO,
                                                                          REPO,
                                                                          "com.example",
                                                                          "order-rules",
                                                                          "1.0.0",
                                                                          "Example Order - XML Schema and business rules",
                                                                          null,
                                                                          null,
                                                                          null,
                                                                          "com.example:order:1.0.0",
                                                                          "order-sch",
                                                                          null,
                                                                          null,
                                                                          "order.sch",
                                                                          aSch);
    final WizardPlan aPlan = m_aService.plan (aRequest);
    assertNotNull (aPlan.getVesXml (), _errors (aPlan));

    final VesType aGenerated = _parseVES (_bytes (aPlan.getVesXml ()));
    final VesType aHandWritten = _parseVES (_read ("com.example:order-rules:1.0.0", ".ves"));
    // Compared via the model, not bytes (the hand-written file has a license header comment)
    assertEquals (aHandWritten, aGenerated);

    // The resource is the same file; the VES differs in bytes only - the WORM policy applies
    assertEquals (EWizardItemState.IDENTICAL, aPlan.getAllItems ().get (0).getState ());
    assertEquals (EWizardItemState.CONFLICT, aPlan.getAllItems ().get (1).getState ());
    assertFalse (aPlan.isOK ());
  }

  @Test
  public void testCommitSchAsIsForEachEngine ()
  {
    int nIndex = 0;
    for (final ESchematronWizardEngine eEngine : ESchematronWizardEngine.values ())
    {
      final String sArtifact = "rules" + (++nIndex);
      final SchematronWizardRequest aRequest = _request (ESchematronWizardMode.AS_IS,
                                                         eEngine,
                                                         sArtifact,
                                                         "1.0.0",
                                                         "my.sch",
                                                         _bytes (SCH));
      final WizardResult aResult = m_aService.commit (aRequest, false);
      assertEquals (EWizardOutcome.COMPLETED, aResult.getOutcome (), aResult.getMessage () + _errors (aResult.getPlan ()));

      // The Schematron is stored unchanged
      assertArrayEquals (_bytes (SCH), _read ("com.example:" + sArtifact + "-sch:1.0.0", ".sch"));
      final VesType aVes = _parseVES (_read ("com.example:" + sArtifact + ":1.0.0", ".ves"));
      assertNull (aVes.getXsd ());
      assertEquals (1, aVes.getSchematronCount ());
      assertEquals ("sch", aVes.getSchematronAtIndex (0).getResource ().getType ());
      assertEquals (sArtifact + "-sch", aVes.getSchematronAtIndex (0).getResource ().getArtifactId ());
      assertEquals (eEngine.getID (), aVes.getSchematronAtIndex (0).getEngine ());
    }
    assertEquals ("iso-schematron", ESchematronWizardEngine.ISO.getID ());
    assertEquals ("schxslt", ESchematronWizardEngine.SCHXSLT.getID ());
    assertEquals ("schxslt2", ESchematronWizardEngine.SCHXSLT2.getID ());
  }

  @Test
  public void testCommitIsAudited ()
  {
    final SchematronWizardRequest aRequest = _request (ESchematronWizardMode.AS_IS,
                                                       ESchematronWizardEngine.ISO,
                                                       "audited",
                                                       "1.0.0",
                                                       "my.sch",
                                                       _bytes (SCH));
    assertEquals (EWizardOutcome.COMPLETED, m_aService.commit (aRequest, false).getOutcome ());
    synchronized (m_aAuditItems)
    {
      // Both uploads and the wizard
      assertEquals (3, m_aAuditItems.size (), m_aAuditItems.toString ());
      final String sWizard = m_aAuditItems.get (2).getAction ();
      assertTrue (sWizard.contains (SchematronWizardService.AUDIT_ACTION), sWizard);
      assertTrue (sWizard.contains ("COMPLETED"), sWizard);
      // The hash of the original input, mode, engine and the version of ph-schematron
      assertTrue (sWizard.contains ("input-sha256=" + UploadHelper.getSha256Hex (_bytes (SCH))), sWizard);
      assertTrue (sWizard.contains ("mode=as-is"), sWizard);
      assertTrue (sWizard.contains ("engine=iso-schematron"), sWizard);
      assertTrue (sWizard.contains ("ph-schematron="), sWizard);
    }
  }

  @Test
  public void testTranspileForEachEngine () throws Exception
  {
    int nIndex = 0;
    for (final ESchematronWizardEngine eEngine : ESchematronWizardEngine.values ())
    {
      final String sArtifact = "tr" + (++nIndex);
      final SchematronWizardRequest aRequest = _request (ESchematronWizardMode.TRANSPILE,
                                                         eEngine,
                                                         sArtifact,
                                                         "1.0.0",
                                                         "my.sch",
                                                         _bytes (SCH));
      final WizardPlan aPlan = m_aService.plan (aRequest);
      assertTrue (aPlan.isOK (), eEngine + ": " + _errors (aPlan));
      // Only the XSLT, no source Schematron
      assertEquals (2, aPlan.getAllItems ().size ());
      assertEquals ("com.example:" + sArtifact + "-xslt:1", aPlan.getAllItems ().get (0).getCoordinate ());
      assertEquals (".xslt", aPlan.getAllItems ().get (0).getFileExt ());
      assertTrue (aPlan.getVesXml ().contains ("<type>xslt</type>"));
      // No engine for the type xslt
      assertFalse (aPlan.getVesXml ().contains ("<engine>"), aPlan.getVesXml ());

      final WizardResult aResult = m_aService.commit (aRequest, false);
      assertEquals (EWizardOutcome.COMPLETED, aResult.getOutcome (), eEngine + ": " + aResult.getMessage ());
      assertFalse (_exists ("com.example:" + sArtifact + "-sch:1.0.0", ".sch"));
      assertFalse (_exists ("com.example:" + sArtifact + ":1.0.0", ".sch"));

      final byte [] aXslt = _read ("com.example:" + sArtifact + "-xslt:1.0.0", ".xslt");
      assertNotNull (aXslt);
      final String sXslt = new String (aXslt, StandardCharsets.UTF_8);
      assertTrue (sXslt.contains ("Transpiled by phorm-uploader"), sXslt.substring (0, 300));
      assertTrue (sXslt.contains ("using the engine " + eEngine.getID ()));

      // The VES
      final VesType aVes = _parseVES (_read ("com.example:" + sArtifact + ":1.0.0", ".ves"));
      assertEquals ("xslt", aVes.getSchematronAtIndex (0).getResource ().getType ());
      assertNull (aVes.getSchematronAtIndex (0).getEngine ());

      // The XSLT validates the same documents as the Schematron with the engine does
      final AbstractSchematronXSLTBasedResource <?> aDirect = _engine (eEngine, _bytes (SCH));
      final AbstractSchematronXSLTBasedResource <?> aTranspiled = _xsltEngine (aXslt);
      assertTrue (_failed (aTranspiled, XML_VALID).isEmpty ());
      assertEquals (_failed (aDirect, XML_VALID), _failed (aTranspiled, XML_VALID));
      assertEquals (1, _failed (aTranspiled, XML_NO_ID).size (), eEngine.toString ());
      assertEquals (_failed (aDirect, XML_NO_ID), _failed (aTranspiled, XML_NO_ID));
    }
  }

  @Test
  public void testTranspileOfIsoIsDeterministic ()
  {
    final SchematronWizardRequest aRequest = _request (ESchematronWizardMode.TRANSPILE,
                                                       ESchematronWizardEngine.ISO,
                                                       "det",
                                                       "1.0.0",
                                                       "my.sch",
                                                       _bytes (SCH));
    final WizardPlan aPlan1 = m_aService.plan (aRequest);
    final WizardPlan aPlan2 = m_aService.plan (aRequest);
    assertTrue (aPlan1.isOK (), _errors (aPlan1));
    assertEquals (aPlan1.getAllItems ().get (0).getSha256 (), aPlan2.getAllItems ().get (0).getSha256 ());
    assertEquals (aPlan1.getVesXml (), aPlan2.getVesXml ());
  }

  @Test
  public void testTranspileOfSchXsltDiffersPerRunButTheSameInputIsRecognised ()
  {
    // The names in the XSLT of SchXslt and SchXslt2 differ from run to run, so the check of the
    // hash alone would refuse the second run for a release version
    for (final ESchematronWizardEngine eEngine : new ESchematronWizardEngine [] { ESchematronWizardEngine.SCHXSLT,
                                                                                  ESchematronWizardEngine.SCHXSLT2 })
    {
      final String sArtifact = "rec" + eEngine.ordinal ();
      final SchematronWizardRequest aRequest = _request (ESchematronWizardMode.TRANSPILE,
                                                         eEngine,
                                                         sArtifact,
                                                         "1.0.0",
                                                         "my.sch",
                                                         _bytes (SCH));
      assertEquals (EWizardOutcome.COMPLETED, m_aService.commit (aRequest, false).getOutcome ());
      final byte [] aStored = _read ("com.example:" + sArtifact + "-xslt:1.0.0", ".xslt");

      // Second run: everything is present, the stored XSLT is kept
      final WizardPlan aPlan = m_aService.plan (aRequest);
      assertTrue (aPlan.isOK (), _errors (aPlan));
      assertTrue (aPlan.isNothingToDo (), aPlan.getAllItems ().toString ());
      assertTrue (aPlan.getAllInfos ().containsAny (x -> x.contains ("is kept")) ||
                  Arrays.equals (aStored, aPlan.getResourceBytes ()));
      final WizardResult aResult = m_aService.commit (aRequest, false);
      assertEquals (EWizardOutcome.COMPLETED, aResult.getOutcome (), aResult.getMessage ());
      assertEquals (EWizardStepState.ALREADY_PRESENT, aResult.getAllSteps ().get (0).getState ());
      assertArrayEquals (aStored, _read ("com.example:" + sArtifact + "-xslt:1.0.0", ".xslt"));

      // Another Schematron is a different input
      final SchematronWizardRequest aOther = _request (ESchematronWizardMode.TRANSPILE,
                                                       eEngine,
                                                       sArtifact,
                                                       "1.0.0",
                                                       "my.sch",
                                                       _bytes (SCH.replace ("An order needs an id", "Other")));
      final WizardPlan aOtherPlan = m_aService.plan (aOther);
      assertFalse (aOtherPlan.isOK ());
      assertEquals (EWizardItemState.CONFLICT, aOtherPlan.getAllItems ().get (0).getState ());
    }
  }

  @Test
  public void testZipWithAbstractPatternAsIs () throws Exception
  {
    final SchematronWizardRequest aRequest = _request (ESchematronWizardMode.AS_IS,
                                                       ESchematronWizardEngine.ISO,
                                                       "zipped",
                                                       "1.0.0",
                                                       "main.sch",
                                                       "x.zip",
                                                       _zipWithAbstractPattern ());
    final WizardPlan aPlan = m_aService.plan (aRequest);
    assertTrue (aPlan.isOK (), _errors (aPlan));
    assertEquals ("main.sch", aPlan.getMain ());
    assertEquals (2, aPlan.getAllMainCandidates ().size ());

    final WizardResult aResult = m_aService.commit (aRequest, false);
    assertEquals (EWizardOutcome.COMPLETED, aResult.getOutcome (), aResult.getMessage () + _errors (aResult.getPlan ()));
    final byte [] aStored = _read ("com.example:zipped-sch:1.0.0", ".sch");
    assertNotNull (aStored);
    final String sStored = new String (aStored, StandardCharsets.UTF_8);
    // The abstract pattern is resolved
    assertFalse (sStored.contains ("is-a"), sStored);
    assertFalse (sStored.contains ("abstract"), sStored);
    // Not the main file of the ZIP, and the ZIP itself is not stored
    assertNotEquals (SCH_MAIN_NO_INCLUDE, sStored);
    assertNull (_read ("com.example:zipped-sch:1.0.0", ".zip"));

    final AbstractSchematronXSLTBasedResource <?> aEngine = _engine (ESchematronWizardEngine.ISO, aStored);
    assertTrue (_failed (aEngine, XML_VALID).isEmpty ());
    assertEquals (1, _failed (aEngine, XML_NO_ID).size ());
    assertEquals (1, _failed (aEngine, XML_NO_NAME).size ());
  }

  @Test
  public void testZipWithAbstractPatternTranspile () throws Exception
  {
    final SchematronWizardRequest aRequest = _request (ESchematronWizardMode.TRANSPILE,
                                                       ESchematronWizardEngine.SCHXSLT2,
                                                       "zipxslt",
                                                       "1.0.0",
                                                       "main.sch",
                                                       "x.zip",
                                                       _zipWithAbstractPattern ());
    final WizardResult aResult = m_aService.commit (aRequest, false);
    assertEquals (EWizardOutcome.COMPLETED, aResult.getOutcome (), aResult.getMessage () + _errors (aResult.getPlan ()));
    assertFalse (_exists ("com.example:zipxslt-sch:1.0.0", ".sch"));

    final AbstractSchematronXSLTBasedResource <?> aEngine = _xsltEngine (_read ("com.example:zipxslt-xslt:1.0.0",
                                                                                ".xslt"));
    assertTrue (_failed (aEngine, XML_VALID).isEmpty ());
    assertEquals (1, _failed (aEngine, XML_NO_ID).size ());
    assertEquals (1, _failed (aEngine, XML_NO_NAME).size ());

    // The hash of the uploaded ZIP is in the audit record, not the one of the resolved Schematron
    synchronized (m_aAuditItems)
    {
      final String sWizard = m_aAuditItems.get (m_aAuditItems.size () - 1).getAction ();
      assertTrue (sWizard.contains ("input-sha256=" + UploadHelper.getSha256Hex (_zipWithAbstractPatternUnchecked ())),
                  sWizard);
      assertTrue (sWizard.contains ("mode=transpile"), sWizard);
    }
  }

  private static byte [] _zipWithAbstractPatternUnchecked ()
  {
    try
    {
      return _zipWithAbstractPattern ();
    }
    catch (final IOException ex)
    {
      throw new IllegalStateException (ex);
    }
  }

  /**
   * Blocked upstream: the include resolver of phive (<code>SchematronZipResolver</code> 12.4.0,
   * built on the method <code>ISchematronIncludeResolver.getResolvedSchematronResource (String,
   * IReadableResource)</code> that exists in ph-schematron 10.3.4+ on the v10 branch only) does not
   * work with ph-schematron 11.1.0, where PSReader only calls the method with the href.
   */
  @Disabled ("Blocked upstream: phive 12.4.0 SchematronZipResolver and ph-schematron 11.1.0 include resolver API")
  @Test
  public void testZipAsIsStoresOneResolvedSchematron () throws Exception
  {
    final byte [] aZip = _validZip ();
    final SchematronWizardRequest aRequest = _request (ESchematronWizardMode.AS_IS,
                                                       ESchematronWizardEngine.ISO,
                                                       "zipped",
                                                       "1.0.0",
                                                       "main.sch",
                                                       "x.zip",
                                                       aZip);
    final WizardResult aResult = m_aService.commit (aRequest, false);
    assertEquals (EWizardOutcome.COMPLETED, aResult.getOutcome (), aResult.getMessage () + _errors (aResult.getPlan ()));

    final byte [] aStored = _read ("com.example:zipped-sch:1.0.0", ".sch");
    assertNotNull (aStored);
    assertFalse (new String (aStored, StandardCharsets.UTF_8).contains ("<include"));
    assertFalse (new String (aStored, StandardCharsets.UTF_8).contains ("is-a"));
    // Not the main file of the ZIP
    assertNotEquals (SCH_MAIN, new String (aStored, StandardCharsets.UTF_8));
    assertNull (_read ("com.example:zipped-sch:1.0.0", ".zip"));

    // The stored Schematron finds the problems of the included file and of the abstract pattern
    final AbstractSchematronXSLTBasedResource <?> aEngine = _engine (ESchematronWizardEngine.ISO, aStored);
    assertTrue (_failed (aEngine, XML_VALID).isEmpty ());
    assertEquals (1, _failed (aEngine, XML_NO_ID).size ());
    assertEquals (1, _failed (aEngine, XML_NO_NAME).size ());
  }

  @Disabled ("Blocked upstream: phive 12.4.0 SchematronZipResolver and ph-schematron 11.1.0 include resolver API")
  @Test
  public void testZipTranspile () throws Exception
  {
    final SchematronWizardRequest aRequest = _request (ESchematronWizardMode.TRANSPILE,
                                                       ESchematronWizardEngine.SCHXSLT2,
                                                       "zipxslt",
                                                       "1.0.0",
                                                       "main.sch",
                                                       "x.zip",
                                                       _validZip ());
    final WizardResult aResult = m_aService.commit (aRequest, false);
    assertEquals (EWizardOutcome.COMPLETED, aResult.getOutcome (), aResult.getMessage () + _errors (aResult.getPlan ()));
    assertFalse (_exists ("com.example:zipxslt-sch:1.0.0", ".sch"));

    final byte [] aXslt = _read ("com.example:zipxslt-xslt:1.0.0", ".xslt");
    final AbstractSchematronXSLTBasedResource <?> aEngine = _xsltEngine (aXslt);
    assertTrue (_failed (aEngine, XML_VALID).isEmpty ());
    assertEquals (1, _failed (aEngine, XML_NO_ID).size ());
    assertEquals (1, _failed (aEngine, XML_NO_NAME).size ());
  }

  @Test
  public void testZipWithSeveralSchematronsNeedsMain () throws IOException
  {
    final WizardPlan aPlan = m_aService.plan (_request (ESchematronWizardMode.AS_IS,
                                                        null,
                                                        "zipped",
                                                        "1.0.0",
                                                        "x.zip",
                                                        _validZip ()));
    // Two Schematrons and no main: the user has to select one
    assertFalse (aPlan.isOK ());
    assertTrue (_hasError (aPlan, "select the main Schematron"), _errors (aPlan));
    assertEquals (2, aPlan.getAllMainCandidates ().size ());
    assertTrue (aPlan.getAllMainCandidates ().contains ("main.sch"));
    assertTrue (aPlan.getAllMainCandidates ().contains ("rules/name.sch"));
  }

  @Test
  public void testZipIgnoresTheMacOSFolder () throws IOException
  {
    // macOS adds resource forks with the name and extension of the real file
    final WizardPlan aPlan = m_aService.plan (_request (ESchematronWizardMode.AS_IS,
                                                        null,
                                                        "zipped",
                                                        "1.0.0",
                                                        "x.zip",
                                                        _zip ("sub/only.sch",
                                                              SCH,
                                                              "__MACOSX/sub/._only.sch",
                                                              "not a Schematron")));
    assertTrue (aPlan.isOK (), _errors (aPlan));
    assertEquals ("sub/only.sch", aPlan.getMain ());
    assertTrue (aPlan.getAllInfos ().toString ().contains ("1 entries of the folder __MACOSX/"),
                aPlan.getAllInfos ().toString ());
  }

  @Test
  public void testZipWithOneSchematronUsesIt () throws IOException
  {
    final WizardPlan aPlan = m_aService.plan (_request (ESchematronWizardMode.AS_IS,
                                                        null,
                                                        "zipped",
                                                        "1.0.0",
                                                        "x.zip",
                                                        _zip ("sub/only.sch", SCH)));
    assertTrue (aPlan.isOK (), _errors (aPlan));
    assertEquals ("sub/only.sch", aPlan.getMain ());
  }

  @Test
  public void testZipRefusals () throws IOException
  {
    // The main does not exist
    WizardPlan aPlan = m_aService.plan (_request (ESchematronWizardMode.AS_IS,
                                                  null,
                                                  "z",
                                                  "1.0.0",
                                                  "nothere.sch",
                                                  "x.zip",
                                                  _validZip ()));
    assertTrue (_hasError (aPlan, "does not contain the main Schematron"), _errors (aPlan));

    // The main is no Schematron
    aPlan = m_aService.plan (_request (ESchematronWizardMode.AS_IS,
                                       null,
                                       "z",
                                       "1.0.0",
                                       "rules/name.txt",
                                       "x.zip",
                                       _zip ("rules/name.txt", "x", "main.sch", SCH)));
    assertFalse (aPlan.isOK ());
    assertTrue (_hasError (aPlan, ".sch"), _errors (aPlan));

    // No Schematron at all
    aPlan = m_aService.plan (_request (ESchematronWizardMode.AS_IS,
                                       null,
                                       "z",
                                       "1.0.0",
                                       "x.zip",
                                       _zip ("a.txt", "x")));
    assertTrue (_hasError (aPlan, "contains no Schematron"), _errors (aPlan));

    // Not a ZIP
    aPlan = m_aService.plan (_request (ESchematronWizardMode.AS_IS, null, "z", "1.0.0", "x.zip", _bytes ("nope")));
    assertFalse (aPlan.isOK ());
  }

  @Disabled ("Blocked upstream: phive 12.4.0 SchematronZipResolver and ph-schematron 11.1.0 include resolver API")
  @Test
  public void testZipIncludeRefusals () throws IOException
  {
    WizardPlan aPlan;
    // An include that is not in the ZIP
    aPlan = m_aService.plan (_request (ESchematronWizardMode.AS_IS,
                                       null,
                                       "z",
                                       "1.0.0",
                                       "main.sch",
                                       "x.zip",
                                       _zip ("main.sch", SCH_MAIN)));
    assertFalse (aPlan.isOK ());
    assertTrue (_hasError (aPlan, "rules/name.sch"), _errors (aPlan));

    // An include of an absolute URL is never fetched
    aPlan = m_aService.plan (_request (ESchematronWizardMode.AS_IS,
                                       null,
                                       "z",
                                       "1.0.0",
                                       "main.sch",
                                       "x.zip",
                                       _zip ("main.sch",
                                             SCH_MAIN.replace ("rules/name.sch", "file:///etc/passwd"))));
    assertFalse (aPlan.isOK ());
    assertTrue (_hasError (aPlan, "relative path inside the ZIP"), _errors (aPlan));
  }

  @Test
  public void testZipLimits () throws IOException
  {
    final SchematronWizardService aSmall = new SchematronWizardService (m_aRegistry,
                                                                        m_aUploadService,
                                                                        LOCK_TIMEOUT,
                                                                        ZIP_MAX_UNZIPPED,
                                                                        1);
    WizardPlan aPlan = aSmall.plan (_request (ESchematronWizardMode.AS_IS,
                                              null,
                                              "z",
                                              "1.0.0",
                                              "main.sch",
                                              "x.zip",
                                              _validZip ()));
    assertFalse (aPlan.isOK ());

    final SchematronWizardService aTiny = new SchematronWizardService (m_aRegistry,
                                                                       m_aUploadService,
                                                                       LOCK_TIMEOUT,
                                                                       100,
                                                                       ZIP_MAX_ENTRIES);
    aPlan = aTiny.plan (_request (ESchematronWizardMode.AS_IS,
                                  null,
                                  "z",
                                  "1.0.0",
                                  "main.sch",
                                  "x.zip",
                                  _validZip ()));
    assertFalse (aPlan.isOK ());
  }

  @Test
  public void testSingleSchWithIncludeIsRefused ()
  {
    final WizardPlan aPlan = m_aService.plan (_request (ESchematronWizardMode.AS_IS,
                                                        null,
                                                        "inc",
                                                        "1.0.0",
                                                        "my.sch",
                                                        _bytes (SCH_MAIN)));
    assertFalse (aPlan.isOK ());
    assertTrue (_hasError (aPlan, "cannot include other files"), _errors (aPlan));
    assertTrue (_hasError (aPlan, "rules/name.sch"), _errors (aPlan));
  }

  @Test
  public void testBrokenSchematronIsRefused ()
  {
    // An assert without a test
    final String sBroken = SCH.replace ("test=\"o:id\"", "");
    WizardPlan aPlan = m_aService.plan (_request (ESchematronWizardMode.AS_IS,
                                                  null,
                                                  "broken",
                                                  "1.0.0",
                                                  "my.sch",
                                                  _bytes (sBroken)));
    assertFalse (aPlan.isOK ());
    assertTrue (aPlan.getAllItems ().isEmpty ());

    // Not XML
    aPlan = m_aService.plan (_request (ESchematronWizardMode.TRANSPILE,
                                       null,
                                       "broken",
                                       "1.0.0",
                                       "my.sch",
                                       _bytes ("this is no XML")));
    assertFalse (aPlan.isOK ());

    // Wrong root element
    aPlan = m_aService.plan (_request (ESchematronWizardMode.AS_IS,
                                       null,
                                       "broken",
                                       "1.0.0",
                                       "my.sch",
                                       _bytes ("<root/>")));
    assertFalse (aPlan.isOK ());
    assertFalse (_exists ("com.example:broken:1.0.0", ".ves"));
  }

  @Test
  public void testXsltAsIs () throws Exception
  {
    final SchematronWizardRequest aRequest = _request (null, null, "xs", "1.0.0", "rules.xslt", _bytes (XSLT));
    assertEquals (ESchematronWizardMode.XSLT, aRequest.getMode ());
    final WizardResult aResult = m_aService.commit (aRequest, false);
    assertEquals (EWizardOutcome.COMPLETED, aResult.getOutcome (), aResult.getMessage () + _errors (aResult.getPlan ()));

    assertArrayEquals (_bytes (XSLT), _read ("com.example:xs-xslt:1.0.0", ".xslt"));
    final VesType aVes = _parseVES (_read ("com.example:xs:1.0.0", ".ves"));
    assertEquals ("xslt", aVes.getSchematronAtIndex (0).getResource ().getType ());
    assertNull (aVes.getSchematronAtIndex (0).getEngine ());

    // The extension .xsl is accepted too
    final WizardPlan aPlan = m_aService.plan (_request (null, null, "xs2", "1.0.0", "rules.xsl", _bytes (XSLT)));
    assertTrue (aPlan.isOK (), _errors (aPlan));
    assertEquals (".xslt", aPlan.getAllItems ().get (0).getFileExt ());
  }

  @Test
  public void testXsltWithIncludeOrImportIsRefused ()
  {
    for (final String sElement : new String [] { "include", "import" })
    {
      final String sXslt = XSLT.replace ("<xsl:template",
                                         "<xsl:" + sElement + " href=\"other.xslt\"/>\n  <xsl:template");
      final WizardPlan aPlan = m_aService.plan (_request (null, null, "xi", "1.0.0", "rules.xslt", _bytes (sXslt)));
      assertFalse (aPlan.isOK ());
      assertTrue (_hasError (aPlan, "xsl:" + sElement), _errors (aPlan));
      assertTrue (_hasError (aPlan, "without xsl:include or xsl:import"), _errors (aPlan));
    }
  }

  @Test
  public void testBrokenXsltIsRefused ()
  {
    // Compiles only if the template is valid XSLT
    final String sBroken = XSLT.replace ("<svrl:schematron-output/>", "<xsl:value-of select=\"unknown-function(1)\"/>");
    WizardPlan aPlan = m_aService.plan (_request (null, null, "bx", "1.0.0", "rules.xslt", _bytes (sBroken)));
    assertFalse (aPlan.isOK ());
    assertTrue (aPlan.getAllItems ().isEmpty ());

    // Not XSLT
    aPlan = m_aService.plan (_request (null, null, "bx", "1.0.0", "rules.xslt", _bytes ("<root/>")));
    assertFalse (aPlan.isOK ());
  }

  @Test
  public void testModeMustMatchTheFile ()
  {
    WizardPlan aPlan = m_aService.plan (_request (ESchematronWizardMode.AS_IS,
                                                  null,
                                                  "mm",
                                                  "1.0.0",
                                                  "rules.xslt",
                                                  _bytes (XSLT)));
    assertFalse (aPlan.isOK ());
    assertTrue (_hasError (aPlan, "can only be uploaded in the mode"), _errors (aPlan));

    aPlan = m_aService.plan (_request (ESchematronWizardMode.XSLT, null, "mm", "1.0.0", "my.sch", _bytes (SCH)));
    assertFalse (aPlan.isOK ());
    assertTrue (_hasError (aPlan, "needs an XSLT file"), _errors (aPlan));

    // Unknown extension
    aPlan = m_aService.plan (_request (null, null, "mm", "1.0.0", "my.txt", _bytes (SCH)));
    assertFalse (aPlan.isOK ());
    assertTrue (_hasError (aPlan, "file extension"), _errors (aPlan));
  }

  @Test
  public void testRerunIsIdempotentAndPartialRunIsCompleted ()
  {
    final SchematronWizardRequest aRequest = _request (ESchematronWizardMode.TRANSPILE,
                                                       ESchematronWizardEngine.SCHXSLT2,
                                                       "again",
                                                       "1.0.0",
                                                       "my.sch",
                                                       _bytes (SCH));
    // Only the resource was written (a run that stopped after the first step)
    final WizardPlan aPlan = m_aService.plan (aRequest);
    assertTrue (aPlan.isOK (), _errors (aPlan));
    final byte [] aXslt = aPlan.getResourceBytes ();
    final UploadResult aUpload = m_aUploadService.upload (new UploadRequest (REPO,
                                                                             "com.example:again-xslt:1.0.0",
                                                                             "a.xslt",
                                                                             aXslt.length,
                                                                             () -> aXslt,
                                                                             null,
                                                                             false));
    assertEquals (EUploadOutcome.UPLOADED, aUpload.getOutcome (), aUpload.getMessage ());

    final WizardPlan aPlan2 = m_aService.plan (aRequest);
    assertTrue (aPlan2.isOK (), _errors (aPlan2));
    assertEquals (EWizardItemState.IDENTICAL, aPlan2.getAllItems ().get (0).getState ());
    assertEquals (EWizardItemState.NEW, aPlan2.getAllItems ().get (1).getState ());

    WizardResult aResult = m_aService.commit (aRequest, false);
    assertEquals (EWizardOutcome.COMPLETED, aResult.getOutcome (), aResult.getMessage ());
    assertEquals (EWizardStepState.ALREADY_PRESENT, aResult.getAllSteps ().get (0).getState ());
    assertEquals (EWizardStepState.DONE, aResult.getAllSteps ().get (1).getState ());

    // And once more: everything is present
    aResult = m_aService.commit (aRequest, false);
    assertEquals (EWizardOutcome.COMPLETED, aResult.getOutcome (), aResult.getMessage ());
    assertTrue (aResult.getPlan ().isNothingToDo ());
    assertEquals (EWizardStepState.ALREADY_PRESENT, aResult.getAllSteps ().get (0).getState ());
    assertEquals (EWizardStepState.ALREADY_PRESENT, aResult.getAllSteps ().get (1).getState ());
  }

  @Test
  public void testWormRefusesDifferentContentOfAReleaseVersion ()
  {
    assertEquals (EWizardOutcome.COMPLETED,
                  m_aService.commit (_request (ESchematronWizardMode.AS_IS,
                                               null,
                                               "worm",
                                               "1.0.0",
                                               "my.sch",
                                               _bytes (SCH)),
                                     false).getOutcome ());

    final SchematronWizardRequest aChanged = _request (ESchematronWizardMode.AS_IS,
                                                       null,
                                                       "worm",
                                                       "1.0.0",
                                                       "my.sch",
                                                       _bytes (SCH.replace ("An order needs an id", "Changed")));
    final WizardPlan aPlan = m_aService.plan (aChanged);
    assertFalse (aPlan.isOK ());
    assertEquals (EWizardItemState.CONFLICT, aPlan.getAllItems ().get (0).getState ());
    final WizardResult aResult = m_aService.commit (aChanged, true);
    assertEquals (EWizardOutcome.REFUSED, aResult.getOutcome ());
    assertArrayEquals (_bytes (SCH), _read ("com.example:worm-sch:1.0.0", ".sch"));
  }

  @Test
  public void testSnapshotOverwriteNeedsConfirmation ()
  {
    assertEquals (EWizardOutcome.COMPLETED,
                  m_aService.commit (_request (ESchematronWizardMode.AS_IS,
                                               null,
                                               "snap",
                                               "1.0.0-SNAPSHOT",
                                               "my.sch",
                                               _bytes (SCH)),
                                     false).getOutcome ());

    final String sChanged = SCH.replace ("An order needs an id", "Changed");
    final SchematronWizardRequest aChanged = _request (ESchematronWizardMode.AS_IS,
                                                       null,
                                                       "snap",
                                                       "1.0.0-SNAPSHOT",
                                                       "my.sch",
                                                       _bytes (sChanged));
    final WizardPlan aPlan = m_aService.plan (aChanged);
    assertTrue (aPlan.isOK (), _errors (aPlan));
    assertTrue (aPlan.isOverwriteConfirmationNeeded ());

    assertEquals (EWizardOutcome.REFUSED, m_aService.commit (aChanged, false).getOutcome ());
    assertArrayEquals (_bytes (SCH), _read ("com.example:snap-sch:1.0.0-SNAPSHOT", ".sch"));
    assertEquals (EWizardOutcome.COMPLETED, m_aService.commit (aChanged, true).getOutcome ());
    assertArrayEquals (_bytes (sChanged), _read ("com.example:snap-sch:1.0.0-SNAPSHOT", ".sch"));
  }

  @Test
  public void testRequiresSameRepositoryVES ()
  {
    final SchematronWizardRequest aOK = new SchematronWizardRequest (ESchematronWizardMode.AS_IS,
                                                                     null,
                                                                     REPO,
                                                                     "com.example",
                                                                     "extra",
                                                                     "1.0.0",
                                                                     "Extra",
                                                                     null,
                                                                     "Apache-2.0",
                                                                     null,
                                                                     "com.example:order:1.0.0",
                                                                     null,
                                                                     null,
                                                                     null,
                                                                     "my.sch",
                                                                     _bytes (SCH));
    final WizardPlan aPlan = m_aService.plan (aOK);
    assertTrue (aPlan.isOK (), _errors (aPlan));
    assertTrue (aPlan.getVesXml ().contains ("<artifactId>order</artifactId>"));
    assertTrue (aPlan.getVesXml ().contains ("Apache-2.0"));

    final SchematronWizardRequest aMissing = new SchematronWizardRequest (ESchematronWizardMode.AS_IS,
                                                                          null,
                                                                          REPO,
                                                                          "com.example",
                                                                          "extra",
                                                                          "1.0.0",
                                                                          "Extra",
                                                                          null,
                                                                          null,
                                                                          null,
                                                                          "com.example:nothere:1.0.0",
                                                                          null,
                                                                          null,
                                                                          null,
                                                                          "my.sch",
                                                                          _bytes (SCH));
    final WizardPlan aPlan2 = m_aService.plan (aMissing);
    assertFalse (aPlan2.isOK ());
    assertTrue (_hasError (aPlan2, "does not exist in the repository"), _errors (aPlan2));
  }

  @Test
  public void testVersionSuggestionAndPrefill ()
  {
    assertEquals (EWizardOutcome.COMPLETED,
                  m_aService.commit (_request (ESchematronWizardMode.AS_IS,
                                               ESchematronWizardEngine.ISO,
                                               "pre",
                                               "1.0.0",
                                               "my.sch",
                                               _bytes (SCH)),
                                     false).getOutcome ());

    final VersionSuggestion aSuggestion = m_aService.suggestVersion (REPO, "com.example", "pre");
    assertNotNull (aSuggestion);
    assertEquals ("1.0.1", aSuggestion.getNextMicro ());
    assertEquals ("1.1.0", aSuggestion.getNextMinor ());
    assertEquals ("2.0.0", aSuggestion.getNextMajor ());
    final VersionSuggestion aNew = m_aService.suggestVersion (REPO, "com.example", "unknown");
    assertNotNull (aNew);
    assertNull (aNew.getBase ());
    assertNull (m_aService.suggestVersion ("nope", "com.example", "pre"));

    final WizardPrefill aPrefill = m_aService.loadPrefill (REPO, "com.example:pre:1.0.0");
    assertTrue (aPrefill.isSuccess (), aPrefill.getError ());
    assertEquals ("com.example", aPrefill.getGroupID ());
    assertEquals ("pre", aPrefill.getArtifactID ());
    assertEquals ("Wizard pre", aPrefill.getName ());
    assertEquals ("pre-sch", aPrefill.getResourceArtifactID ());
    assertEquals ("sch", aPrefill.getResourceType ());
    assertEquals ("iso-schematron", aPrefill.getEngine ());
    assertNull (aPrefill.getMain ());

    // A VES of an XSD cannot be used
    final WizardPrefill aXsd = m_aService.loadPrefill (REPO, "com.example:order:1.0.0");
    assertFalse (aXsd.isSuccess ());
    assertTrue (aXsd.getError ().contains ("0 Schematron sections"), aXsd.getError ());
    assertFalse (m_aService.loadPrefill (REPO, "com.example:nothere:1.0.0").isSuccess ());
    assertFalse (m_aService.loadPrefill (REPO, "invalid").isSuccess ());
  }

  @Test
  public void testNotWritableOrUnknownRepository ()
  {
    final SchematronWizardRequest aRequest = new SchematronWizardRequest (ESchematronWizardMode.AS_IS,
                                                                          null,
                                                                          "unknown",
                                                                          "com.example",
                                                                          "x",
                                                                          "1.0.0",
                                                                          "X",
                                                                          null,
                                                                          null,
                                                                          null,
                                                                          null,
                                                                          null,
                                                                          null,
                                                                          null,
                                                                          "my.sch",
                                                                          _bytes (SCH));
    assertFalse (m_aService.plan (aRequest).isOK ());
    assertEquals (EWizardOutcome.REFUSED, m_aService.commit (aRequest, false).getOutcome ());
  }

  @Test
  public void testTooLargeAndEmptyFile ()
  {
    final WizardPlan aPlan = m_aService.plan (_request (ESchematronWizardMode.AS_IS,
                                                        null,
                                                        "big",
                                                        "1.0.0",
                                                        "my.sch",
                                                        new byte [(int) MAX_SIZE + 1]));
    assertTrue (_hasError (aPlan, "at most"), _errors (aPlan));
    final WizardPlan aEmpty = m_aService.plan (_request (ESchematronWizardMode.AS_IS,
                                                         null,
                                                         "big",
                                                         "1.0.0",
                                                         "my.sch",
                                                         new byte [0]));
    assertTrue (_hasError (aEmpty, "empty"), _errors (aEmpty));
  }
}
