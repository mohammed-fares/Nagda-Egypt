/**
 * Server-side dispatcher for Nagda Egypt marketing campaigns.
 * Never returns fake success when platform API credentials are missing.
 * Configure secrets via:
 *   firebase functions:secrets:set META_ADS_ACCESS_TOKEN
 *   firebase functions:secrets:set META_AD_ACCOUNT_ID
 *   firebase functions:secrets:set GOOGLE_ADS_DEVELOPER_TOKEN
 *   firebase functions:secrets:set GOOGLE_ADS_CUSTOMER_ID
 *   firebase functions:secrets:set TIKTOK_ACCESS_TOKEN
 *   firebase functions:secrets:set TIKTOK_ADVERTISER_ID
 */

async function publishToMetaAds(campaign) {
  const token = process.env.META_ADS_ACCESS_TOKEN;
  const accountId = process.env.META_AD_ACCOUNT_ID;
  if (!token || !accountId) {
    return { status: "NOT_CONFIGURED", platform: "META", published: false };
  }

  const response = await fetch(
    `https://graph.facebook.com/v21.0/${encodeURIComponent(accountId)}/campaigns`,
    {
      method: "POST",
      headers: {
        "Content-Type": "application/json",
        Authorization: `Bearer ${token}`,
      },
      body: JSON.stringify({
        name: `Nagda_AI_${Date.now()}_${String(campaign.targetSegment || "CAIRO").slice(0, 40)}`,
        objective: "OUTCOME_LEADS",
        status: "PAUSED", // Requires explicit admin review before spending budget
        special_ad_categories: [],
      }),
    }
  );

  if (!response.ok) {
    return {
      status: "PROVIDER_ERROR",
      platform: "META",
      published: false,
      httpStatus: response.status,
    };
  }

  const data = await response.json();
  return {
    status: "PAUSED_DRAFT_CREATED",
    platform: "META",
    published: false,
    providerCampaignId: data.id || null,
  };
}

async function publishToGoogleAds(campaign) {
  const developerToken = process.env.GOOGLE_ADS_DEVELOPER_TOKEN;
  const customerId = process.env.GOOGLE_ADS_CUSTOMER_ID;
  if (!developerToken || !customerId) {
    return { status: "NOT_CONFIGURED", platform: "GOOGLE", published: false };
  }
  return {
    status: "INTEGRATION_PENDING",
    platform: "GOOGLE",
    published: false,
    campaignTopic: String(campaign.topic || "").slice(0, 120),
  };
}

async function publishToTikTokAds(campaign) {
  const token = process.env.TIKTOK_ACCESS_TOKEN;
  const advertiserId = process.env.TIKTOK_ADVERTISER_ID;
  if (!token || !advertiserId) {
    return { status: "NOT_CONFIGURED", platform: "TIKTOK", published: false };
  }
  return {
    status: "INTEGRATION_PENDING",
    platform: "TIKTOK",
    published: false,
    campaignTopic: String(campaign.topic || "").slice(0, 120),
  };
}

module.exports = {
  publishToMetaAds,
  publishToGoogleAds,
  publishToTikTokAds,
};
