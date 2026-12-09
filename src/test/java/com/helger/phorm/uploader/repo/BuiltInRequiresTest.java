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
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.helger.base.io.nonblocking.NonBlockingByteArrayInputStream;
import com.helger.config.ConfigFactory;
import com.helger.diagnostics.error.list.ErrorList;
import com.helger.diver.api.coord.DVRCoordinate;
import com.helger.diver.repo.RepoStorageKeyOfArtefact;
import com.helger.diver.repo.toc.IRepoStorageWithToc;
import com.helger.phive.ves.model.v1.VES1Marshaller;
import com.helger.phive.ves.v10.VesType;
import com.helger.phorm.client.PhormClient;
import com.helger.phorm.uploader.phorm.FakePhorm;
import com.helger.phorm.uploader.phorm.PhormService;
import com.helger.scuba.api.spi.IUploadContainerContext;
import com.helger.scuba.validator.UploadContentValidator;

/**
 * Test that a VES can require a rule set that is built into phorm: the wizards accept it when phorm
 * lists it, refuse it otherwise, and the content check of ph-scuba and phive passes only with the
 * requirement resolver backed by phorm.
 *
 * @author Philip Helger
 */
public final class BuiltInRequiresTest
{
  private static final String REPO = "rw";
  private static final long MAX_SIZE = 1_000_000;
  private static final long LOCK_TIMEOUT = 5_000;
  private static final String NS = "urn:example:builtin:1.0";

  @TempDir
  private Path m_aTempDir;
  private Path m_aRepoDir;
  private FakePhorm m_aFake;
  private PhormService m_aPhorm;
  private RepositoryRegistry m_aRegistry;

  @BeforeEach
  public void setUp () throws IOException
  {
    m_aFake = new FakePhorm ();
    m_aPhorm = new PhormService (PhormClient.builder ().baseURL (m_aFake.getBaseURL ()).build (),
                                 false,
                                 false,
                                 Set.of (),
                                 0);
    m_aRepoDir = m_aTempDir.resolve ("repo");
    TestRepositories.copyExampleRepository (m_aRepoDir);
    final Path aConfig = m_aTempDir.resolve ("repositories.xml");
    TestRepositories.writeConfig (aConfig, REPO, m_aRepoDir, true);
    m_aRegistry = new RepositoryRegistry (RepositoryLoader.load (aConfig.toString (),
                                                                 ConfigFactory.getDefaultConfig ()),
                                          () -> RepositoryLoader.load (aConfig.toString (),
                                                                       ConfigFactory.getDefaultConfig ()));
  }

  @AfterEach
  public void tearDown () throws Exception
  {
    m_aRegistry.onBeforeDestroy (null);
    m_aFake.stop ();
  }

  private XsdWizardService _wizard (final boolean bWithResolver)
  {
    final UploadService aUpload = new UploadService (m_aRegistry, MAX_SIZE, LOCK_TIMEOUT);
    if (bWithResolver)
      aUpload.setRequirementResolver (m_aPhorm.getRequirementResolver ());
    return new XsdWizardService (m_aRegistry, aUpload, LOCK_TIMEOUT, 1_000_000, 100);
  }

  private static byte [] _xsd ()
  {
    return ("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n" +
            "<xs:schema xmlns:xs=\"http://www.w3.org/2001/XMLSchema\" xmlns=\"" +
            NS +
            "\" targetNamespace=\"" +
            NS +
            "\" elementFormDefault=\"qualified\"><xs:element name=\"root\" type=\"xs:string\"/></xs:schema>\n").getBytes (java.nio.charset.StandardCharsets.UTF_8);
  }

  private static XsdWizardRequest _request (final String sArtifact, final String sRequires)
  {
    return new XsdWizardRequest (REPO,
                                 "com.example",
                                 sArtifact,
                                 "1.0.0",
                                 "Builtin " + sArtifact,
                                 null,
                                 null,
                                 null,
                                 sRequires,
                                 null,
                                 null,
                                 null,
                                 "rules.xsd",
                                 _xsd ());
  }

  @Test
  public void testBuiltInRequiresIsAcceptedAndWritten () throws Exception
  {
    final XsdWizardService aWizard = _wizard (true);
    final XsdWizardRequest aRequest = _request ("with-builtin", FakePhorm.BUILTIN_VESID);

    final WizardPlan aPlan = aWizard.plan (aRequest);
    assertTrue (aPlan.isOK (), String.join ("; ", aPlan.getAllErrors ()));
    assertTrue (aPlan.getAllInfos ().stream ().anyMatch (x -> x.contains ("built into phorm")));

    final WizardResult aResult = aWizard.commit (aRequest, false);
    assertEquals (EWizardOutcome.COMPLETED, aResult.getOutcome (), aResult.getMessage ());

    final byte [] aVesBytes = Files.readAllBytes (m_aRepoDir.resolve ("com/example/with-builtin/1/with-builtin-1.ves"));
    final VesType aVes = new VES1Marshaller ().read (new ByteArrayInputStream (aVesBytes));
    assertNotNull (aVes);
    assertNotNull (aVes.getRequires ());
    assertEquals ("eu.test.builtin", aVes.getRequires ().getGroupId ());
    assertEquals ("invoice", aVes.getRequires ().getArtifactId ());

    // The content check of the stored VES: only with the resolver backed by phorm
    final IRepoStorageWithToc aStorage = m_aRegistry.getLoadResult ()
                                                    .getEntryOfID (REPO)
                                                    .getStorage ()
                                                    .getRepoStorage ();
    assertTrue (aStorage.exists (RepoStorageKeyOfArtefact.of (DVRCoordinate.parseOrNull ("com.example:with-builtin:1.0.0"),
                                                              ".ves")));
    final ErrorList aWithout = new ErrorList ();
    assertFalse (new UploadContentValidator (aStorage).validateContent ("",
                                                                        ".ves",
                                                                        new NonBlockingByteArrayInputStream (aVesBytes),
                                                                        (IUploadContainerContext) null,
                                                                        aWithout));
    final ErrorList aWith = new ErrorList ();
    assertTrue (new UploadService (m_aRegistry, MAX_SIZE, LOCK_TIMEOUT).setRequirementResolver (m_aPhorm
                                                                                                        .getRequirementResolver ())
                                                                       .createContentValidator (aStorage)
                                                                       .validateContent ("",
                                                                                         ".ves",
                                                                                         new NonBlockingByteArrayInputStream (aVesBytes),
                                                                                         (IUploadContainerContext) null,
                                                                                         aWith),
                aWith.getAllErrors ().toString ());

    // The validate page: same decision
    assertFalse (new ValidateService (m_aRegistry, MAX_SIZE).validate (REPO, "x.ves", aVesBytes.length, () -> aVesBytes)
                                                            .isValid ());
    assertTrue (new ValidateService (m_aRegistry, MAX_SIZE).setRequirementResolver (m_aPhorm.getRequirementResolver ())
                                                           .validate (REPO, "x.ves", aVesBytes.length, () -> aVesBytes)
                                                           .isValid ());
  }

  @Test
  public void testUnknownVESIDIsRefused ()
  {
    final WizardPlan aPlan = _wizard (true).plan (_request ("unknown", "eu.test.builtin:nothing:1.0.0"));
    assertFalse (aPlan.isOK ());
    assertTrue (aPlan.getAllErrors ()
                     .stream ()
                     .anyMatch (x -> x.contains ("neither in the repository") || x.contains ("exists neither")),
                String.join ("; ", aPlan.getAllErrors ()));
  }

  @Test
  public void testRuleSetOfAnExternalRepositoryIsNotBuiltIn ()
  {
    final WizardPlan aPlan = _wizard (true).plan (_request ("external", FakePhorm.EXTERNAL_VESID));
    assertFalse (aPlan.isOK ());
  }

  @Test
  public void testPhormNotConfigured ()
  {
    // Not configured: no resolver in the service
    final WizardPlan aPlan = _wizard (false).plan (_request ("no-phorm", FakePhorm.BUILTIN_VESID));
    assertFalse (aPlan.isOK ());
    assertTrue (aPlan.getAllErrors ().stream ().anyMatch (x -> x.contains ("not configured")),
                String.join ("; ", aPlan.getAllErrors ()));
  }

  @Test
  public void testPhormDown ()
  {
    m_aFake.stop ();
    final WizardPlan aPlan = _wizard (true).plan (_request ("down", FakePhorm.BUILTIN_VESID));
    assertFalse (aPlan.isOK ());
    assertTrue (aPlan.getAllErrors ().stream ().anyMatch (x -> x.contains ("cannot be checked right now")),
                String.join ("; ", aPlan.getAllErrors ()));
  }

  @Test
  public void testSameRepositoryStillWorks ()
  {
    // The example repository contains com.example:order:1.0.0
    final WizardPlan aPlan = _wizard (true).plan (_request ("same-repo", "com.example:order:1.0.0"));
    assertTrue (aPlan.isOK (), String.join ("; ", aPlan.getAllErrors ()));
    assertTrue (aPlan.getAllInfos ().stream ().anyMatch (x -> x.contains ("contained in the repository")));
  }
}
