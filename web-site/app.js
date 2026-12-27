// Set window.NAGDA_CONTACT_ENDPOINT after deploying Cloud Function submitContactInquiry.
const CONTACT_ENDPOINT = window.NAGDA_CONTACT_ENDPOINT || "";

let lang = "ar";
function t(ar, en) {
  return lang === "ar" ? ar : en;
}

function applyLang() {
  document.documentElement.lang = lang;
  document.documentElement.dir = lang === "ar" ? "rtl" : "ltr";
  document.getElementById("lang-btn").textContent = lang === "ar" ? "EN" : "ع";
  document.querySelectorAll("[data-ar][data-en]").forEach((el) => {
    el.textContent = t(el.dataset.ar, el.dataset.en);
  });
}

document.getElementById("lang-btn").addEventListener("click", () => {
  lang = lang === "ar" ? "en" : "ar";
  applyLang();
});

document.getElementById("contact-form").addEventListener("submit", async (e) => {
  e.preventDefault();
  const statusEl = document.getElementById("form-status");
  if (!CONTACT_ENDPOINT) {
    statusEl.textContent = t(
      "النموذج جاهز تقنياً، لكن نقطة الخادم submitContactInquiry غير مفعّلة بعد على هذا النطاق.",
      "Form is ready, but the submitContactInquiry Cloud Function endpoint is not yet configured for this domain."
    );
    return;
  }
  const payload = {
    name: document.getElementById("c-name").value.trim(),
    email: document.getElementById("c-email").value.trim(),
    phone: document.getElementById("c-phone").value.trim(),
    topic: document.getElementById("c-topic").value,
    message: document.getElementById("c-message").value.trim(),
  };
  try {
    const res = await fetch(CONTACT_ENDPOINT, {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify(payload),
    });
    const data = await res.json();
    if (res.ok && data.ok) {
      statusEl.textContent = t("تم إرسال رسالتك بنجاح! رقم المرجع: ", "Inquiry received! Ref: ") + data.inquiryId;
      e.target.reset();
    } else {
      statusEl.textContent = data.error || t("تعذّر الإرسال، تحقق من البيانات.", "Submission failed, please check inputs.");
    }
  } catch (_) {
    statusEl.textContent = t("تعذّر الاتصال بالخادم حالياً.", "Unable to reach server right now.");
  }
});

applyLang();
