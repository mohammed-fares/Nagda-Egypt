/**
 * Server-side reference dispatcher for Nagda Egypt autonomous marketing campaigns.
 * Deploy inside Firebase Cloud Functions and configure secrets via:
 *   firebase functions:secrets:set GEMINI_API_KEY
 *   firebase functions:secrets:set META_ADS_ACCESS_TOKEN
 *   firebase functions:secrets:set META_AD_ACCOUNT_ID
 *   firebase functions:secrets:set GOOGLE_ADS_DEVELOPER_TOKEN
 *   firebase functions:secrets:set GOOGLE_ADS_CLIENT_ID
 *   firebase functions:secrets:set GOOGLE_ADS_REFRESH_TOKEN
 *   firebase functions:secrets:set GOOGLE_ADS_CUSTOMER_ID
 *   firebase functions:secrets:set TIKTOK_ACCESS_TOKEN
 *   firebase functions:secrets:set TIKTOK_ADVERTISER_ID
 */

async function publishToMetaAds(campaign) {
  const token = process.env.META_ADS_ACCESS_TOKEN;
  const accountId = process.env.META_AD_ACCOUNT_ID; // e.g. act_123456789
  if (!token || !accountId) {
    return { status: "LOCAL_DRAFT_READY", platform: "META" };
  }

  const response = await fetch(
    `https://graph.facebook.com/v21.0/${accountId}/campaigns`,
    {
      method: "POST",
      headers: {
        "Content-Type": "application/json",
        Authorization: `Bearer ${token}`,
      },
      body: JSON.stringify({
        name: `Nagda_AI_${Date.now()}_${campaign.targetSegment || "CAIRO"}`,
        objective: "OUTCOME_LEADS",
        status: "PAUSED", // Review before switching to ACTIVE
        special_ad_categories: [],
      }),
    }
  );
  return await response.json();
}

async function publishToGoogleAds(campaign) {
  const developerToken = process.env.GOOGLE_ADS_DEVELOPER_TOKEN;
  const customerId = process.env.GOOGLE_ADS_CUSTOMER_ID;
  if (!developerToken || !customerId) {
    return { status: "LOCAL_DRAFT_READY", platform: "GOOGLE" };
  }
  return {
    status: "READY_FOR_OAUTH_DISPATCH",
    platform: "GOOGLE",
    customerId,
    campaignTopic: campaign.topic || "",
  };
}

async function publishToTikTokAds(campaign) {
  const token = process.env.TIKTOK_ACCESS_TOKEN;
  const advertiserId = process.env.TIKTOK_ADVERTISER_ID;
  if (!token || !advertiserId) {
    return { status: "LOCAL_DRAFT_READY", platform: "TIKTOK" };
  }
  return {
    status: "READY_FOR_DISPATCH",
    platform: "TIKTOK",
    advertiserId,
    campaignTopic: campaign.topic || "",
  };
}

module.exports = {
  publishToMetaAds,
  publishToGoogleAds,
  publishToTikTokAds,
};
