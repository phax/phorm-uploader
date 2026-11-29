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
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.helger.config.ConfigFactory;
import com.helger.diver.api.coord.DVRCoordinate;
import com.helger.diver.repo.RepoStorageKeyOfArtefact;

/**
 * Test class for the locking of class {@link RepositoryRegistry}: writes are serialised per
 * repository and a reload waits for running actions.
 *
 * @author Philip Helger
 */
public final class RepositoryRegistryLockTest
{
  @TempDir
  private Path m_aTempDir;

  private RepositoryRegistry m_aRegistry;
  private ExecutorService m_aExec;

  @BeforeEach
  public void setUp () throws Exception
  {
    final Path aRepoDir = m_aTempDir.resolve ("repo");
    TestRepositories.copyExampleRepository (aRepoDir);
    final Path aConfig = m_aTempDir.resolve ("repositories.xml");
    TestRepositories.writeConfig (aConfig, "rw", aRepoDir, true);
    m_aRegistry = new RepositoryRegistry (RepositoryLoader.load (aConfig.toString (), ConfigFactory.getDefaultConfig ()),
                                          () -> RepositoryLoader.load (aConfig.toString (),
                                                                       ConfigFactory.getDefaultConfig ()));
    m_aExec = Executors.newFixedThreadPool (6);
  }

  @AfterEach
  public void tearDown () throws Exception
  {
    m_aExec.shutdownNow ();
    m_aRegistry.onBeforeDestroy (null);
  }

  @Test
  public void testWritesToOneRepositoryAreSerialised () throws Exception
  {
    final AtomicInteger aRunning = new AtomicInteger (0);
    final AtomicInteger aMaxRunning = new AtomicInteger (0);
    final AtomicInteger aDone = new AtomicInteger (0);
    final CountDownLatch aStart = new CountDownLatch (1);
    final Future <?> [] aFutures = new Future <?> [6];
    for (int i = 0; i < aFutures.length; i++)
      aFutures[i] = m_aExec.submit ( () -> {
        aStart.await ();
        return m_aRegistry.withWriteAccess ("rw", 10_000, aEntry -> {
          final int nNow = aRunning.incrementAndGet ();
          aMaxRunning.accumulateAndGet (nNow, Math::max);
          try
          {
            Thread.sleep (30);
          }
          catch (final InterruptedException ex)
          {
            Thread.currentThread ().interrupt ();
          }
          aRunning.decrementAndGet ();
          return Integer.valueOf (aDone.incrementAndGet ());
        });
      });
    aStart.countDown ();
    for (final Future <?> aFuture : aFutures)
      aFuture.get (30, TimeUnit.SECONDS);
    assertEquals (6, aDone.get ());
    assertEquals (1, aMaxRunning.get ());
  }

  @Test
  public void testReadsRunInParallel () throws Exception
  {
    final CountDownLatch aBothInside = new CountDownLatch (2);
    final Future <Boolean> aA = m_aExec.submit ( () -> m_aRegistry.withReadAccess ("rw", aEntry -> {
      aBothInside.countDown ();
      try
      {
        return Boolean.valueOf (aBothInside.await (5, TimeUnit.SECONDS));
      }
      catch (final InterruptedException ex)
      {
        return Boolean.FALSE;
      }
    }));
    final Future <Boolean> aB = m_aExec.submit ( () -> m_aRegistry.withReadAccess ("rw", aEntry -> {
      aBothInside.countDown ();
      try
      {
        return Boolean.valueOf (aBothInside.await (5, TimeUnit.SECONDS));
      }
      catch (final InterruptedException ex)
      {
        return Boolean.FALSE;
      }
    }));
    assertTrue (aA.get (10, TimeUnit.SECONDS).booleanValue ());
    assertTrue (aB.get (10, TimeUnit.SECONDS).booleanValue ());
  }

  @Test
  public void testReloadWaitsForRunningWrite () throws Exception
  {
    final CountDownLatch aInside = new CountDownLatch (1);
    final CountDownLatch aRelease = new CountDownLatch (1);
    final AtomicBoolean aStorageUsableAtTheEnd = new AtomicBoolean (false);
    final RepositoryLoadResult aBefore = m_aRegistry.getLoadResult ();

    final Future <?> aWriter = m_aExec.submit ( () -> m_aRegistry.withWriteAccess ("rw", 10_000, aEntry -> {
      aInside.countDown ();
      try
      {
        aRelease.await (20, TimeUnit.SECONDS);
      }
      catch (final InterruptedException ex)
      {
        Thread.currentThread ().interrupt ();
      }
      // The reload must not have closed the storage in the meantime
      aStorageUsableAtTheEnd.set (aEntry.getStorage ()
                                        .getRepoStorage ()
                                        .exists (RepoStorageKeyOfArtefact.of (DVRCoordinate.parseOrNull ("com.example:order-xsd:1"), ".xsd")));
      return null;
    }));
    assertTrue (aInside.await (5, TimeUnit.SECONDS));

    final Future <RepositoryLoadResult> aReload = m_aExec.submit ( () -> m_aRegistry.reload ());
    // The reload cannot finish while the write runs
    Thread.sleep (400);
    assertFalse (aReload.isDone ());
    assertEquals (aBefore, m_aRegistry.getLoadResult ());

    aRelease.countDown ();
    aWriter.get (10, TimeUnit.SECONDS);
    final RepositoryLoadResult aAfter = aReload.get (10, TimeUnit.SECONDS);
    assertTrue (aStorageUsableAtTheEnd.get ());
    assertNotSame (aBefore, aAfter);
    assertEquals (aAfter, m_aRegistry.getLoadResult ());
    assertTrue (aAfter.getEntryOfID ("rw").isOpen ());
  }

  @Test
  public void testNewActionsWaitForARunningReload () throws Exception
  {
    // A write that starts after a (slow) reload sees the new state: it does not use a closed storage
    final CountDownLatch aLoaderEntered = new CountDownLatch (1);
    final CountDownLatch aLoaderRelease = new CountDownLatch (1);
    final Path aConfig = m_aTempDir.resolve ("repositories.xml");
    final RepositoryRegistry aSlow = new RepositoryRegistry (m_aRegistry.getLoadResult (), () -> {
      aLoaderEntered.countDown ();
      try
      {
        aLoaderRelease.await (20, TimeUnit.SECONDS);
      }
      catch (final InterruptedException ex)
      {
        Thread.currentThread ().interrupt ();
      }
      return RepositoryLoader.load (aConfig.toString (), ConfigFactory.getDefaultConfig ());
    });
    final Future <?> aReload = m_aExec.submit ( () -> aSlow.reload ());
    assertTrue (aLoaderEntered.await (5, TimeUnit.SECONDS));
    // While the new state is loaded, the old one is still usable
    assertEquals (Boolean.TRUE, aSlow.withWriteAccess ("rw", 5_000, aEntry -> Boolean.valueOf (aEntry.isOpen ())));
    aLoaderRelease.countDown ();
    aReload.get (10, TimeUnit.SECONDS);
    assertEquals (Boolean.TRUE, aSlow.withReadAccess ("rw", aEntry -> Boolean.valueOf (aEntry.isOpen ())));
    aSlow.onBeforeDestroy (null);
  }

  @Test
  public void testErrors () throws Exception
  {
    RepositoryAccessException ex = assertThrows (RepositoryAccessException.class,
                                                 () -> m_aRegistry.withReadAccess ("nope", aEntry -> null));
    assertEquals (RepositoryAccessException.EReason.UNKNOWN_REPOSITORY, ex.getReason ());
    ex = assertThrows (RepositoryAccessException.class, () -> m_aRegistry.withWriteAccess (null, 100, aEntry -> null));
    assertEquals (RepositoryAccessException.EReason.UNKNOWN_REPOSITORY, ex.getReason ());
    assertNotNull (ex.getMessage ());

    // The lock is released after an exception of the action
    assertThrows (IllegalStateException.class, () -> m_aRegistry.withWriteAccess ("rw", 1_000, aEntry -> {
      throw new IllegalStateException ("expected");
    }));
    assertEquals (Boolean.TRUE, m_aRegistry.withWriteAccess ("rw", 1_000, aEntry -> Boolean.TRUE));
  }
}
