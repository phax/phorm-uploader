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

import java.net.URI;
import java.time.Duration;
import java.util.Set;
import java.util.concurrent.locks.ReentrantLock;

import org.apache.hc.core5.util.Timeout;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.helger.annotation.concurrent.GuardedBy;
import com.helger.annotation.concurrent.ThreadSafe;
import com.helger.annotation.style.UsedViaReflection;
import com.helger.annotation.style.VisibleForTesting;
import com.helger.collection.commons.CommonsArrayList;
import com.helger.collection.commons.ICommonsList;
import com.helger.diagnostics.error.IError;
import com.helger.diver.api.coord.DVRCoordinate;
import com.helger.httpclient.HttpClientSettings;
import com.helger.phorm.client.PhormClient;
import com.helger.phorm.client.PhormClientException;
import com.helger.phorm.client.PhormRepository;
import com.helger.phorm.client.PhormRepositoryReloadResult;
import com.helger.phorm.client.PhormRepositoryStatus;
import com.helger.phorm.uploader.config.AppSettings;
import com.helger.phorm.uploader.text.EPhormText;
import com.helger.phorm.uploader.text.LocalizedMessage;
import com.helger.photon.audit.AuditHelper;
import com.helger.scope.IScope;
import com.helger.scope.singleton.AbstractGlobalSingleton;

/**
 * The connection to phorm, based on the phorm client: version, readiness, the list of VESIDs
 * (cached for a short time), the repositories as phorm sees them and the reload of them. All
 * methods return result objects and never throw into the pages; the messages are safe to show (no
 * token, no user info of the URL).
 *
 * @author Philip Helger
 */
@ThreadSafe
public final class PhormService extends AbstractGlobalSingleton
{
  private static final Logger LOGGER = LoggerFactory.getLogger (PhormService.class);
  private static final String AUDIT_RELOAD = "phorm-reload";

  private PhormClient m_aClient;
  private String m_sBaseURL;
  private boolean m_bAdminTokenConfigured;
  private volatile boolean m_bAutoReload;
  private Set <String> m_aBackedRepositoryIDs = Set.of ();
  private long m_nCacheMillis;
  private String [] m_aSecrets = {};
  private final PhormRequirementResolver m_aResolver = new PhormRequirementResolver (this::getVESIDs);

  private final ReentrantLock m_aReloadLock = new ReentrantLock ();
  @GuardedBy ("m_aRWLock")
  private PhormVESIDList m_aCachedList;
  @GuardedBy ("m_aRWLock")
  private long m_nCachedAtMillis;
  @GuardedBy ("m_aRWLock")
  private PhormReloadResult m_aLastReload;
  @GuardedBy ("m_aRWLock")
  private PhormStatus m_aCachedState;
  @GuardedBy ("m_aRWLock")
  private long m_nCachedStateAtMillis;

  @Deprecated (forRemoval = false)
  @UsedViaReflection
  public PhormService ()
  {}

  /**
   * Constructor for tests and other callers that bring their own client.
   *
   * @param aClient
   *        The client to use. <code>null</code> means "not configured".
   * @param bAdminTokenConfigured
   *        <code>true</code> if the client has an admin token.
   * @param bAutoReload
   *        <code>true</code> to reload automatically after a commit.
   * @param aBackedRepositoryIDs
   *        The IDs of the uploader repositories that phorm reads. May not be <code>null</code>.
   * @param nCacheMillis
   *        The cache duration of the list of VESIDs in milliseconds.
   * @param aSecrets
   *        The values that must never appear in a message.
   */
  @VisibleForTesting
  public PhormService (@Nullable final PhormClient aClient,
                       final boolean bAdminTokenConfigured,
                       final boolean bAutoReload,
                       @NonNull final Set <String> aBackedRepositoryIDs,
                       final long nCacheMillis,
                       @NonNull final String... aSecrets)
  {
    m_aClient = aClient;
    m_sBaseURL = aClient == null ? null : _stripUserInfo (aClient.getBaseURL ());
    m_bAdminTokenConfigured = bAdminTokenConfigured;
    m_bAutoReload = bAutoReload;
    m_aBackedRepositoryIDs = Set.copyOf (aBackedRepositoryIDs);
    m_nCacheMillis = nCacheMillis;
    m_aSecrets = aSecrets;
  }

  @NonNull
  public static PhormService getInstance ()
  {
    return getGlobalSingleton (PhormService.class);
  }

  @Override
  protected void onAfterInstantiation (@NonNull final IScope aScope)
  {
    final String sBaseURL = AppSettings.getPhormBaseURL ();
    m_bAutoReload = AppSettings.isPhormAutoReload ();
    m_aBackedRepositoryIDs = Set.copyOf (AppSettings.getPhormBackedRepositoryIDs ());
    m_nCacheMillis = AppSettings.getPhormCacheMillis ();
    if (sBaseURL == null || sBaseURL.isBlank ())
    {
      LOGGER.info ("The connection to phorm is not configured ('phorm.uploader.phorm.url')");
      return;
    }
    final String sToken = AppSettings.getPhormToken ();
    final String sAdminToken = AppSettings.getPhormAdminToken ();
    final Timeout aTimeout = Timeout.ofMilliseconds (AppSettings.getPhormTimeoutMillis ());
    try
    {
      final HttpClientSettings aSettings = new HttpClientSettings ();
      aSettings.setConnectTimeout (aTimeout);
      aSettings.setConnectionRequestTimeout (aTimeout);
      aSettings.setResponseTimeout (aTimeout);
      m_aClient = PhormClient.builder ()
                             .baseURL (sBaseURL.trim ())
                             .token (sToken)
                             .adminToken (sAdminToken)
                             .maxResponseSize (AppSettings.getPhormMaxResponseSize ())
                             .httpClientSettings (aSettings)
                             .build ();
      m_sBaseURL = _stripUserInfo (m_aClient.getBaseURL ());
      m_bAdminTokenConfigured = sAdminToken != null && !sAdminToken.isBlank ();
      m_aSecrets = new String [] { sToken == null ? "" : sToken, sAdminToken == null ? "" : sAdminToken };
      LOGGER.info ("The connection to phorm is configured for '" +
                   m_sBaseURL +
                   "' (admin API " +
                   (m_bAdminTokenConfigured ? "enabled" : "disabled") +
                   ", auto reload " +
                   (m_bAutoReload ? "on" : "off") +
                   ")");
    }
    catch (final RuntimeException ex)
    {
      LOGGER.error ("The connection to phorm could not be configured: " + _safe (ex));
    }
  }

  @Override
  protected void onBeforeDestroy (@NonNull final IScope aScopeToBeDestroyed) throws Exception
  {
    if (m_aClient != null)
      m_aClient.close ();
  }

  @NonNull
  private static String _stripUserInfo (@NonNull final String sURL)
  {
    try
    {
      final URI aURI = URI.create (sURL);
      if (aURI.getUserInfo () == null)
        return sURL;
      return new URI (aURI.getScheme (), null, aURI.getHost (), aURI.getPort (), aURI.getPath (), null, null)
                                                                                                             .toString ();
    }
    catch (final Exception ex)
    {
      return "(invalid URL)";
    }
  }

  @NonNull
  private String _safe (@NonNull final Exception ex)
  {
    String sMsg = ex.getClass ().getSimpleName () + (ex.getMessage () == null ? "" : ": " + ex.getMessage ());
    for (final String sSecret : m_aSecrets)
      if (sSecret != null && !sSecret.isEmpty ())
        sMsg = sMsg.replace (sSecret, "***");
    return sMsg;
  }

  /**
   * @return <code>true</code> if a phorm URL is configured and the client could be created.
   */
  public boolean isConfigured ()
  {
    return m_aClient != null;
  }

  /**
   * @return The base URL of phorm without user info or <code>null</code> if not configured.
   */
  @Nullable
  public String getBaseURL ()
  {
    return m_sBaseURL;
  }

  /**
   * @return <code>true</code> if an admin token is configured, so that the reload can be called.
   */
  public boolean isReloadPossible ()
  {
    return m_aClient != null && m_bAdminTokenConfigured;
  }

  /**
   * @return <code>true</code> if phorm is reloaded automatically after a commit to a repository
   *         that phorm reads.
   */
  public boolean isAutoReload ()
  {
    return m_bAutoReload;
  }

  /**
   * Change whether phorm is reloaded automatically after a commit.
   *
   * @param bAutoReload
   *        <code>true</code> for automatic.
   */
  @VisibleForTesting
  public void setAutoReload (final boolean bAutoReload)
  {
    m_bAutoReload = bAutoReload;
  }

  /**
   * @param sRepositoryID
   *        The uploader repository ID. May be <code>null</code>.
   * @return <code>true</code> if phorm reads this repository (configured with
   *         <code>phorm.uploader.phorm.repositories</code>).
   */
  public boolean isPhormBacked (@Nullable final String sRepositoryID)
  {
    return sRepositoryID != null && m_aBackedRepositoryIDs.contains (sRepositoryID);
  }

  /**
   * @return The requirement resolver for the content check of a VES that requires a rule set built
   *         into phorm. Never <code>null</code>; it refuses everything if phorm is not available.
   */
  @NonNull
  public PhormRequirementResolver getRequirementResolver ()
  {
    return m_aResolver;
  }

  /**
   * @param aVESID
   *        The static VESID. May not be <code>null</code>.
   * @return Whether the VESID is built into phorm.
   */
  @NonNull
  public EBuiltInVESCheck checkBuiltIn (@NonNull final DVRCoordinate aVESID)
  {
    return m_aResolver.check (aVESID);
  }

  /**
   * @return The VESIDs of phorm, from the cache if it is younger than the configured duration.
   *         Never <code>null</code>.
   */
  @NonNull
  public PhormVESIDList getVESIDs ()
  {
    if (m_aClient == null)
      return PhormVESIDList.unavailable (LocalizedMessage.of (EPhormText.MSG_NOT_CONNECTED));

    final long nNow = System.currentTimeMillis ();
    final PhormVESIDList aCached = m_aRWLock.readLockedGet (() -> {
      if (m_aCachedList != null && m_nCacheMillis > 0 && nNow - m_nCachedAtMillis < m_nCacheMillis)
        return m_aCachedList;
      return null;
    });
    if (aCached != null)
      return aCached;
    return refreshVESIDs ();
  }

  /**
   * Read the VESIDs from phorm now and replace the cache.
   *
   * @return The VESIDs or the reason why they are not available. Never <code>null</code>.
   */
  @NonNull
  public PhormVESIDList refreshVESIDs ()
  {
    if (m_aClient == null)
      return PhormVESIDList.unavailable (LocalizedMessage.of (EPhormText.MSG_NOT_CONNECTED));

    PhormVESIDList ret;
    try
    {
      ret = PhormVESIDList.available (m_aClient.getAllVESIDs (true));
    }
    catch (final PhormClientException | RuntimeException ex)
    {
      ret = PhormVESIDList.unavailable (LocalizedMessage.of (EPhormText.MSG_VESIDS_NOT_READ, _safe (ex)));
    }
    final PhormVESIDList aRet = ret;
    m_aRWLock.writeLocked (() -> {
      if (aRet.isAvailable ())
      {
        m_aCachedList = aRet;
        m_nCachedAtMillis = System.currentTimeMillis ();
      }
      else
        m_aCachedList = null;
    });
    return aRet;
  }

  /**
   * Query the state of phorm. Calls are made against phorm, so use it for the status page only.
   *
   * @return The status, never <code>null</code>.
   */
  @NonNull
  public PhormStatus getStatus ()
  {
    if (m_aClient == null)
      return new PhormStatus (EPhormState.NOT_CONFIGURED,
                              LocalizedMessage.of (EPhormText.MSG_URL_NOT_SET),
                              null,
                              -1,
                              null,
                              null);

    EPhormState eState;
    LocalizedMessage aMessage;
    try
    {
      if (m_aClient.isReady ())
      {
        eState = EPhormState.READY;
        aMessage = LocalizedMessage.of (EPhormText.MSG_READY);
      }
      else
      {
        // Reachable but 503: still loading its rules after the start
        eState = EPhormState.STARTING;
        aMessage = LocalizedMessage.of (EPhormText.MSG_STARTING);
      }
    }
    catch (final PhormClientException | RuntimeException ex)
    {
      // Tell "not reachable" from "answers unexpectedly"
      try
      {
        m_aClient.isAlive ();
        eState = EPhormState.ERROR;
        aMessage = LocalizedMessage.of (EPhormText.MSG_READINESS_FAILED, _safe (ex));
      }
      catch (final PhormClientException | RuntimeException ex2)
      {
        eState = EPhormState.UNREACHABLE;
        aMessage = LocalizedMessage.of (EPhormText.MSG_UNREACHABLE, m_sBaseURL, _safe (ex2));
      }
    }

    if (eState == EPhormState.UNREACHABLE)
      return new PhormStatus (eState, aMessage, null, -1, null, null);

    String sVersion = null;
    try
    {
      sVersion = m_aClient.getServerVersionAsText ();
    }
    catch (final PhormClientException | RuntimeException ex)
    {
      // Optional information
      LOGGER.warn ("Failed to read the version of phorm: " + _safe (ex));
    }

    final PhormVESIDList aList = refreshVESIDs ();
    final int nVESIDCount = aList.isAvailable () ? aList.size () : -1;

    ICommonsList <PhormRepository> aRepositories = null;
    LocalizedMessage aRepositoriesMessage = null;
    if (m_bAdminTokenConfigured)
    {
      try
      {
        final PhormRepositoryStatus aRepoStatus = m_aClient.getAdminRepositories ();
        aRepositories = aRepoStatus.getAllRepositories ();
      }
      catch (final PhormClientException | RuntimeException ex)
      {
        aRepositoriesMessage = LocalizedMessage.of (EPhormText.MSG_REPOS_NOT_READ, _safe (ex));
      }
    }
    else
      aRepositoriesMessage = LocalizedMessage.of (EPhormText.MSG_ADMIN_TOKEN_MISSING);

    return new PhormStatus (eState, aMessage, sVersion, nVESIDCount, aRepositories, aRepositoriesMessage);
  }

  /**
   * Get the readiness of phorm for display in several places. In contrast to {@link #getStatus()}
   * this is cached for the configured duration and reads only the readiness (no version, no list of
   * VESIDs, no repositories), so it is cheap enough for the start page.
   *
   * @return The status with the state and message only, never <code>null</code>.
   */
  @NonNull
  public PhormStatus getCachedState ()
  {
    if (m_aClient == null)
      return getStatus ();

    final long nNow = System.currentTimeMillis ();
    final PhormStatus aCached = m_aRWLock.readLockedGet (() -> {
      if (m_aCachedState != null && m_nCacheMillis > 0 && nNow - m_nCachedStateAtMillis < m_nCacheMillis)
        return m_aCachedState;
      return null;
    });
    if (aCached != null)
      return aCached;

    PhormStatus ret;
    try
    {
      ret = m_aClient.isReady () ? new PhormStatus (EPhormState.READY,
                                                    LocalizedMessage.of (EPhormText.MSG_READY),
                                                    null,
                                                    -1,
                                                    null,
                                                    null) : new PhormStatus (EPhormState.STARTING,
                                                                             LocalizedMessage.of (EPhormText.MSG_STARTING),
                                                                             null,
                                                                             -1,
                                                                             null,
                                                                             null);
    }
    catch (final PhormClientException | RuntimeException ex)
    {
      ret = new PhormStatus (EPhormState.UNREACHABLE,
                             LocalizedMessage.of (EPhormText.MSG_NO_READINESS_ANSWER, m_sBaseURL, _safe (ex)),
                             null,
                             -1,
                             null,
                             null);
    }
    final PhormStatus aRet = ret;
    m_aRWLock.writeLocked (() -> {
      m_aCachedState = aRet;
      m_nCachedStateAtMillis = System.currentTimeMillis ();
    });
    return aRet;
  }

  @NonNull
  private PhormReloadResult _failed (@NonNull final LocalizedMessage aMessage, @Nullable final String sUserID)
  {
    return new PhormReloadResult (false,
                                  aMessage,
                                  new CommonsArrayList <> (),
                                  new CommonsArrayList <> (),
                                  new CommonsArrayList <> (),
                                  sUserID);
  }

  /**
   * Ask phorm to reload its repositories. Only one reload runs at a time. The result is audit
   * logged and remembered as the last reload.
   *
   * @param sUserID
   *        The ID of the user that triggers the reload (for the result only). May be
   *        <code>null</code>.
   * @param sReason
   *        A short reason for the audit, e.g. the commit that caused the reload. May be
   *        <code>null</code>.
   * @return The result, never <code>null</code>.
   */
  @NonNull
  public PhormReloadResult reload (@Nullable final String sUserID, @Nullable final String sReason)
  {
    PhormReloadResult aResult;
    if (m_aClient == null)
      aResult = _failed (LocalizedMessage.of (EPhormText.MSG_NOT_CONNECTED), sUserID);
    else
      if (!m_bAdminTokenConfigured)
        aResult = _failed (LocalizedMessage.of (EPhormText.MSG_RELOAD_NO_ADMIN_TOKEN), sUserID);
      else
      {
        m_aReloadLock.lock ();
        try
        {
          final PhormRepositoryReloadResult aClientResult = m_aClient.reloadAdminRepositories ();
          final ICommonsList <String> aAdded = new CommonsArrayList <> (aClientResult.getAllAddedVESIDs (),
                                                                        DVRCoordinate::getAsSingleID);
          final ICommonsList <String> aRemoved = new CommonsArrayList <> (aClientResult.getAllRemovedVESIDs (),
                                                                          DVRCoordinate::getAsSingleID);
          final ICommonsList <String> aErrors = new CommonsArrayList <> ();
          for (final IError aError : aClientResult.getErrors ())
            aErrors.add (aError.getAsStringLocaleIndepdent ());
          if (aClientResult.isSuccess ())
            aResult = new PhormReloadResult (true,
                                             LocalizedMessage.of (EPhormText.MSG_RELOAD_OK,
                                                                  Integer.toString (aAdded.size ()),
                                                                  Integer.toString (aRemoved.size ())),
                                             aAdded,
                                             aRemoved,
                                             aErrors,
                                             sUserID);
          else
            aResult = new PhormReloadResult (false,
                                             LocalizedMessage.of (EPhormText.MSG_RELOAD_REFUSED),
                                             aAdded,
                                             aRemoved,
                                             aErrors,
                                             sUserID);
        }
        catch (final PhormClientException | RuntimeException ex)
        {
          aResult = _failed (LocalizedMessage.of (EPhormText.MSG_RELOAD_ERROR, _safe (ex)), sUserID);
        }
        finally
        {
          m_aReloadLock.unlock ();
        }
      }

    final PhormReloadResult aFinal = aResult;
    m_aRWLock.writeLocked (() -> {
      m_aLastReload = aFinal;
      // The VESIDs changed
      if (aFinal.isSuccess ())
        m_aCachedList = null;
    });
    final String [] aArgs = { sReason == null ? "" : sReason,
                              Integer.toString (aFinal.getAllAdded ().size ()),
                              Integer.toString (aFinal.getAllRemoved ().size ()) };
    if (aFinal.isSuccess ())
      AuditHelper.onAuditExecuteSuccess (AUDIT_RELOAD, aArgs);
    else
      AuditHelper.onAuditExecuteFailure (AUDIT_RELOAD, aFinal.getMessage ());
    return aFinal;
  }

  /**
   * @return The result of the last reload since the start of the application or <code>null</code>.
   */
  @Nullable
  public PhormReloadResult getLastReload ()
  {
    return m_aRWLock.readLockedGet (() -> m_aLastReload);
  }

  /**
   * @return The duration the VESIDs are cached.
   */
  @NonNull
  public Duration getCacheDuration ()
  {
    return Duration.ofMillis (Math.max (0, m_nCacheMillis));
  }
}
