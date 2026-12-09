const crypto = require("node:crypto");

const API_VERSION = process.env.WHATSAPP_API_VERSION || "v21.0";

function verifyWhatsAppWebhookSignature(rawBodyBuffer, signatureHeader) {
  const appSecret = process.env.WHATSAPP_APP_SECRET;
  if (!appSecret) {
    // Allow local dev testing when WHATSAPP_APP_SECRET is not configured yet
    return process.env.NODE_ENV !== "production";
  }
  if (!signatureHeader || !signatureHeader.startsWith("sha256=")) {
    return false;
  }
  const expected =
    "sha256=" +
    crypto.createHmac("sha256", appSecret).update(rawBodyBuffer).digest("hex");
  const actualBuf = Buffer.from(signatureHeader);
  const expectedBuf = Buffer.from(expected);
  if (actualBuf.length !== expectedBuf.length) return false;
  return crypto.timingSafeEqual(actualBuf, expectedBuf);
}

async function callWhatsAppCloudApi(payload) {
  const phoneNumberId = process.env.WHATSAPP_PHONE_NUMBER_ID;
  const accessToken = process.env.WHATSAPP_ACCESS_TOKEN;

  if (!phoneNumberId || !accessToken || accessToken.includes("YOUR_")) {
    return { ok: true, simulated: true, reason: "WhatsApp Cloud API credentials not configured" };
  }

  const url = `https://graph.facebook.com/${API_VERSION}/${phoneNumberId}/messages`;
  const response = await fetch(url, {
    method: "POST",
    headers: {
      Authorization: `Bearer ${accessToken}`,
      "Content-Type": "application/json"
    },
    body: JSON.stringify({
      messaging_product: "whatsapp",
      recipient_type: "individual",
      ...payload
    })
  });

  const data = await response.json().catch(() => ({}));
  if (!response.ok) {
    throw new Error(`WhatsApp Cloud API error (${response.status}): ${JSON.stringify(data)}`);
  }
  return { ok: true, simulated: false, data };
}

async function sendWhatsAppText(to, body) {
  return callWhatsAppCloudApi({
    to,
    type: "text",
    text: { preview_url: true, body }
  });
}

async function sendWhatsAppImage(to, imageUrl, caption) {
  return callWhatsAppCloudApi({
    to,
    type: "image",
    image: { link: imageUrl, caption }
  });
}

async function sendInteractiveButtons(to, bodyText, buttons) {
  return callWhatsAppCloudApi({
    to,
    type: "interactive",
    interactive: {
      type: "button",
      body: { text: bodyText },
      action: {
        buttons: buttons.slice(0, 3).map((b) => ({
          type: "reply",
          reply: { id: b.id, title: b.title.slice(0, 20) }
        }))
      }
    }
  });
}

async function sendInteractiveList(to, headerText, bodyText, buttonLabel, sections) {
  return callWhatsAppCloudApi({
    to,
    type: "interactive",
    interactive: {
      type: "list",
      header: { type: "text", text: headerText.slice(0, 60) },
      body: { text: bodyText },
      action: {
        button: buttonLabel.slice(0, 20),
        sections: sections.slice(0, 10).map((sec) => ({
          title: sec.title.slice(0, 24),
          rows: sec.rows.slice(0, 10).map((r) => ({
            id: r.id,
            title: r.title.slice(0, 24),
            description: (r.description || "").slice(0, 72)
          }))
        }))
      }
    }
  });
}

async function sendApprovedTemplate(to, templateName, languageCode = "en_IN", parameters = []) {
  return callWhatsAppCloudApi({
    to,
    type: "template",
    template: {
      name: templateName,
      language: { code: languageCode },
      components: parameters.length
        ? [{ type: "body", parameters: parameters.map((text) => ({ type: "text", text: String(text) })) }]
        : []
    }
  });
}

module.exports = {
  verifyWhatsAppWebhookSignature,
  sendWhatsAppText,
  sendWhatsAppImage,
  sendInteractiveButtons,
  sendInteractiveList,
  sendApprovedTemplate
};
