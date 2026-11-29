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
package com.helger.phorm.uploader.phorm;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.helger.diver.api.coord.DVRCoordinate;
import com.helger.phorm.client.PhormClient;
import com.helger.photon.audit.AbstractAuditor;
import com.helger.photon.audit.AuditHelper;
import com.helger.photon.audit.IAuditItem;
import com.helger.photon.audit.IAuditor;

/**
 * Test class for class {@link PhormService} against a fake phorm on a local port.
 *
 * @author Philip Helger
 */
public final class PhormServiceTest
{
  private static final String SECRET_TOKEN = "fake-validation-secret";

  private FakePhorm m_aFake;
  private IAuditor m_aOldAuditor;
  private final List <IAuditItem> m_aAuditItems = new ArrayList <> ();

  @BeforeEach
  public void setUp () throws IOException
  {
    m_aFake = new FakePhorm ();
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
  public void tearDown ()
  {
    AuditHelper.setAuditor (m_aOldAuditor);
    m_aFake.stop ();
  }

  private PhormService _service (final String sAdminToken, final long nMaxResponseSize, final long nCacheMillis)
  {
    final PhormClient aClient = PhormClient.builder ()
                                           .baseURL (m_aFake.getBaseURL ())
                                           .token (SECRET_TOKEN)
                                           .adminToken (sAdminToken)
                                           .maxResponseSize (nMaxResponseSize)
                                           .build ();
    return new PhormService (aClient,
                             sAdminToken != null,
                             false,
                             Set.of ("upload-rules"),
                             nCacheMillis,
                             SECRET_TOKEN,
                             sAdminToken == null ? "" : sAdminToken);
  }

  private static DVRCoordinate _coord (final String sID)
  {
    return DVRCoordinate.parseOrNull (sID);
  }

  @Test
  public void testNotConfigured ()
  {
    final PhormService aService = new PhormService (null, false, false, Set.of (), 1000);
    assertFalse (aService.isConfigured ());
    assertFalse (aService.isReloadPossible ());
    assertEquals (EPhormState.NOT_CONFIGURED, aService.getStatus ().getState ());
    assertEquals (EPhormState.NOT_CONFIGURED, aService.getCachedState ().getState ());
    final PhormVESIDList aList = aService.getVESIDs ();
    assertFalse (aList.isAvailable ());
    assertEquals (EBuiltInVESCheck.UNAVAILABLE, aService.checkBuiltIn (_coord (FakePhorm.BUILTIN_VESID)));
    final PhormReloadResult aReload = aService.reload ("user", "test");
    assertFalse (aReload.isSuccess ());
    assertTrue (aReload.getMessage ().contains ("not configured"));
  }

  @Test
  public void testReadyStatus ()
  {
    final PhormService aService = _service (FakePhorm.ADMIN_TOKEN, 1_000_000, 0);
    assertTrue (aService.isConfigured ());
    assertTrue (aService.isReloadPossible ());
    assertTrue (aService.isPhormBacked ("upload-rules"));
    assertFalse (aService.isPhormBacked ("other"));

    final PhormStatus aStatus = aService.getStatus ();
    assertEquals (EPhormState.READY, aStatus.getState ());
    assertEquals ("2.3", aStatus.getServerVersion ());
    assertEquals (3, aStatus.getVESIDCount ());
    assertTrue (aStatus.hasRepositories ());
    assertEquals (1, aStatus.getAllRepositories ().size ());
    assertEquals ("upload-rules", aStatus.getAllRepositories ().getFirstOrNull ().getID ());
    assertEquals (EPhormState.READY, aService.getCachedState ().getState ());
  }

  @Test
  public void testStatusWithoutAdminToken ()
  {
    final PhormService aService = _service (null, 1_000_000, 0);
    assertFalse (aService.isReloadPossible ());
    final PhormStatus aStatus = aService.getStatus ();
    assertEquals (EPhormState.READY, aStatus.getState ());
    assertFalse (aStatus.hasRepositories ());
    assertNotNull (aStatus.getRepositoriesMessage ());
    final PhormReloadResult aReload = aService.reload ("user", "test");
    assertFalse (aReload.isSuccess ());
    assertEquals (0, m_aFake.getReloadRequestCount ());
  }

  @Test
  public void testStarting ()
  {
    m_aFake.setReady (false);
    final PhormService aService = _service (FakePhorm.ADMIN_TOKEN, 1_000_000, 0);
    assertEquals (EPhormState.STARTING, aService.getStatus ().getState ());
    assertEquals (EPhormState.STARTING, aService.getCachedState ().getState ());
    assertFalse (aService.getStatus ().getState ().isReady ());
  }

  @Test
  public void testUnreachable ()
  {
    final PhormService aService = _service (FakePhorm.ADMIN_TOKEN, 1_000_000, 0);
    m_aFake.stop ();
    final PhormStatus aStatus = aService.getStatus ();
    assertEquals (EPhormState.UNREACHABLE, aStatus.getState ());
    assertNull (aStatus.getServerVersion ());
    assertEquals (EPhormState.UNREACHABLE, aService.getCachedState ().getState ());
    assertFalse (aService.getVESIDs ().isAvailable ());
    assertFalse (aService.reload ("user", "test").isSuccess ());
    // No secret in any message
    assertFalse (aStatus.getMessage ().contains (FakePhorm.ADMIN_TOKEN));
    assertFalse (aStatus.getMessage ().contains (SECRET_TOKEN));
  }

  @Test
  public void testVESIDsBuiltInAndCache ()
  {
    final PhormService aService = _service (FakePhorm.ADMIN_TOKEN, 1_000_000, 60_000);
    final PhormVESIDList aList = aService.getVESIDs ();
    assertTrue (aList.isAvailable ());
    // Also the deprecated one
    assertEquals (3, aList.size ());
    assertEquals (2, aList.getAllBuiltIn ().size ());
    assertTrue (aList.containsBuiltIn (_coord (FakePhorm.BUILTIN_VESID)));
    assertTrue (aList.containsBuiltIn (_coord (FakePhorm.BUILTIN_DEPRECATED_VESID)));
    // Loaded from an external repository: not built in
    assertFalse (aList.containsBuiltIn (_coord (FakePhorm.EXTERNAL_VESID)));
    assertFalse (aList.containsBuiltIn (_coord ("eu.test.builtin:unknown:1.0.0")));

    assertEquals (1, m_aFake.getVESIDRequestCount ());
    // Cached
    aService.getVESIDs ();
    aService.checkBuiltIn (_coord (FakePhorm.BUILTIN_VESID));
    assertEquals (1, m_aFake.getVESIDRequestCount ());
    // Explicit refresh
    aService.refreshVESIDs ();
    assertEquals (2, m_aFake.getVESIDRequestCount ());
  }

  @Test
  public void testBuiltInCheck ()
  {
    final PhormService aService = _service (FakePhorm.ADMIN_TOKEN, 1_000_000, 0);
    assertEquals (EBuiltInVESCheck.FOUND, aService.checkBuiltIn (_coord (FakePhorm.BUILTIN_VESID)));
    assertEquals (EBuiltInVESCheck.NOT_FOUND, aService.checkBuiltIn (_coord ("eu.test.builtin:unknown:1.0.0")));
    assertEquals (EBuiltInVESCheck.NOT_FOUND, aService.checkBuiltIn (_coord (FakePhorm.EXTERNAL_VESID)));
    m_aFake.stop ();
    assertEquals (EBuiltInVESCheck.UNAVAILABLE, aService.checkBuiltIn (_coord (FakePhorm.BUILTIN_VESID)));
  }

  @Test
  public void testOversizeResponseIsRefused ()
  {
    m_aFake.setPadding (5_000);
    final PhormService aService = _service (FakePhorm.ADMIN_TOKEN, 1_000, 0);
    final PhormVESIDList aList = aService.getVESIDs ();
    assertFalse (aList.isAvailable ());
    assertNotNull (aList.getMessage ());
    assertEquals (EBuiltInVESCheck.UNAVAILABLE, aService.checkBuiltIn (_coord (FakePhorm.BUILTIN_VESID)));
  }

  @Test
  public void testReload ()
  {
    final PhormService aService = _service (FakePhorm.ADMIN_TOKEN, 1_000_000, 60_000);
    aService.getVESIDs ();
    assertEquals (1, m_aFake.getVESIDRequestCount ());
    assertNull (aService.getLastReload ());

    final PhormReloadResult aResult = aService.reload ("alice", "unit test");
    assertTrue (aResult.isSuccess ());
    assertEquals (List.of ("com.example:order:1"), aResult.getAllAdded ());
    assertEquals (List.of ("com.example:old:1"), aResult.getAllRemoved ());
    assertEquals ("alice", aResult.getUserID ());
    assertEquals (1, m_aFake.getReloadRequestCount ());
    assertEquals (aResult, aService.getLastReload ());

    // The cache of the VESIDs was dropped
    aService.getVESIDs ();
    assertEquals (2, m_aFake.getVESIDRequestCount ());

    synchronized (m_aAuditItems)
    {
      assertEquals (1, m_aAuditItems.stream ().filter (x -> x.getAction ().contains ("phorm-reload")).count ());
    }
  }

  @Test
  public void testReloadFailureOfPhorm ()
  {
    m_aFake.setReloadResponse ("{\"success\":false,\"errors\":[{\"errorLevel\":\"ERROR\",\"errorText\":\"Broken repository file\"}]}");
    final PhormService aService = _service (FakePhorm.ADMIN_TOKEN, 1_000_000, 0);
    final PhormReloadResult aResult = aService.reload ("alice", "unit test");
    assertFalse (aResult.isSuccess ());
    assertTrue (aResult.getAllErrors ().stream ().anyMatch (x -> x.contains ("Broken repository file")));
  }

  @Test
  public void testReloadWithWrongAdminTokenFailsWithoutLeakingIt ()
  {
    final String sWrong = "wrong-admin-token";
    final PhormService aService = _service (sWrong, 1_000_000, 0);
    final PhormReloadResult aResult = aService.reload ("alice", "unit test");
    assertFalse (aResult.isSuccess ());
    assertFalse (aResult.getMessage ().contains (sWrong));
    assertFalse (aResult.getMessage ().contains (SECRET_TOKEN));
  }

  @Test
  public void testResolverFoundAndNotFound ()
  {
    final PhormService aService = _service (FakePhorm.ADMIN_TOKEN, 1_000_000, 0);
    final PhormRequirementResolver aResolver = aService.getRequirementResolver ();
    assertEquals (EBuiltInVESCheck.FOUND, aResolver.check (_coord (FakePhorm.BUILTIN_VESID)));
    assertEquals (EBuiltInVESCheck.NOT_FOUND, aResolver.check (_coord ("eu.test.builtin:unknown:1.0.0")));
  }
}
