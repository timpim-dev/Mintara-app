package app.mintara.backend

import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.server.application.ApplicationCall
import io.ktor.server.request.header
import io.ktor.server.request.receive
import io.ktor.server.response.respond
import io.ktor.server.response.respondText
import io.ktor.server.routing.Route
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import kotlinx.serialization.Serializable

@Serializable
data class PublicAccountDeleteRequest(
    val email: String,
    val password: String,
)

@Serializable
data class AccountRecoveryRequest(
    val email: String,
)

@Serializable
data class AccountRecoveryConfirmRequest(
    val challengeId: String,
    val code: String,
    val newPassword: String,
)

@Serializable
data class PublicSupportRequest(
    val email: String,
    val subject: String,
    val message: String,
    val continent: String = "UNSPECIFIED",
)

@Serializable
data class SupportStatusPatchRequest(
    val status: String,
)

@Serializable
data class AnonymousCrashTelemetryRequest(
    val appVersion: String = "unknown",
    val platform: String = "Android",
    val continentCode: String = "UNSPECIFIED",
    val summary: String,
)

internal fun extractClientIp(call: ApplicationCall): String =
    call.request.header("CF-Connecting-IP")?.trim()?.takeIf { it.isNotEmpty() }
        ?: call.request.header("X-Forwarded-For")?.substringBefore(',')?.trim()?.takeIf { it.isNotEmpty() }
        ?: call.request.local.remoteHost

internal fun TenantIsolatedStore.findTenantIdByEmail(email: String): String? =
    tenantIdByEmail[email.trim().lowercase()]

internal fun TenantIsolatedStore.verifyAccountCredentials(email: String, password: String): String? {
    val tenantId = findTenantIdByEmail(email) ?: return null
    val acc = accountsByTenant[tenantId] ?: return null
    return if (PasswordHasher.verify(password, acc.passwordHash)) tenantId else null
}

internal fun TenantIsolatedStore.resetPasswordForTenant(tenantId: String, newPassword: String): Boolean {
    val acc = accountsByTenant[tenantId] ?: return false
    acc.passwordHash = PasswordHasher.hash(newPassword)
    acc.lastActiveUtc = System.currentTimeMillis()
    validTokens.entries.removeIf { it.value.substringBefore('|') == tenantId }
    persistState()
    return true
}

internal fun TenantIsolatedStore.createSupportTicket(
    email: String,
    subject: String,
    message: String,
    continent: String,
): SupportTicketRecord {
    val ticket = SupportTicketRecord(
        id = BackendIdGenerator.randomHexToken(6).uppercase(),
        email = email.take(160),
        subject = subject.take(120),
        message = message.take(2000),
        continent = continent.take(24),
        createdAtUtc = System.currentTimeMillis(),
    )
    synchronized(supportTickets) {
        supportTickets.add(0, ticket)
        if (supportTickets.size > 200) supportTickets.removeAt(supportTickets.lastIndex)
    }
    persistState()
    return ticket
}

internal fun TenantIsolatedStore.listSupportTickets(): List<SupportTicketRecord> =
    synchronized(supportTickets) { supportTickets.toList() }

internal fun TenantIsolatedStore.updateSupportTicketStatus(ticketId: String, status: String): SupportTicketRecord? {
    val normalized = if (status.equals("RESOLVED", ignoreCase = true)) "RESOLVED" else "OPEN"
    val updated = synchronized(supportTickets) {
        val idx = supportTickets.indexOfFirst { it.id == ticketId }
        if (idx < 0) return@synchronized null
        val next = supportTickets[idx].copy(status = normalized)
        supportTickets[idx] = next
        next
    }
    if (updated != null) persistState()
    return updated
}

internal fun TenantIsolatedStore.recordAnonymousCrash(
    appVersion: String,
    platform: String,
    continentCode: String,
    summary: String,
): AnonymousCrashRecord {
    val rec = AnonymousCrashRecord(
        id = BackendIdGenerator.randomHexToken(6).uppercase(),
        appVersion = appVersion,
        platform = platform,
        continentCode = continentCode.ifBlank { "UNSPECIFIED" },
        summary = summary,
        receivedAtUtc = System.currentTimeMillis(),
    )
    synchronized(crashReports) {
        crashReports.add(0, rec)
        if (crashReports.size > 150) crashReports.removeAt(crashReports.lastIndex)
    }
    persistState()
    return rec
}

internal fun TenantIsolatedStore.listCrashReports(): List<AnonymousCrashRecord> =
    synchronized(crashReports) { crashReports.toList() }

internal fun Route.registerPublicAccountAndSupportRoutes(
    store: TenantIsolatedStore,
    config: BackendConfig,
    twoFactor: EmailTwoFactorManager,
    mailer: TransactionalEmailSender?,
    authRateLimiter: RequestRateLimiter,
    publicRateLimiter: RequestRateLimiter,
) {
    registerPublicHtmlPages()
    registerAccountRecoveryAndDeleteRoutes(store, twoFactor, authRateLimiter)
    registerSupportAndTelemetryRoutes(store, config, mailer, publicRateLimiter)
}

private fun Route.registerPublicHtmlPages() {
    get("/privacy") { call.respondText(renderPrivacyPolicyHtml(), ContentType.Text.Html) }
    get("/account/delete") { call.respondText(renderAccountDeleteHtml(), ContentType.Text.Html) }
    get("/account/recover") { call.respondText(renderAccountRecoverHtml(), ContentType.Text.Html) }
    get("/support") { call.respondText(renderSupportHtml(), ContentType.Text.Html) }
}

private fun Route.registerAccountRecoveryAndDeleteRoutes(
    store: TenantIsolatedStore,
    twoFactor: EmailTwoFactorManager,
    authRateLimiter: RequestRateLimiter,
) {

    post("/api/v1/public/account/delete") {
        if (!authRateLimiter.allow("pub-del:${extractClientIp(call)}")) {
            return@post call.respond(HttpStatusCode.TooManyRequests, mapOf("error" to "Too many requests"))
        }
        val req = call.receive<PublicAccountDeleteRequest>()
        val email = req.email.trim().lowercase()
        val tenantId = store.verifyAccountCredentials(email, req.password)
            ?: return@post call.respond(HttpStatusCode.Unauthorized, mapOf("error" to "Invalid email or password"))
        store.deleteTenant(tenantId)
        call.respond(HttpStatusCode.OK, mapOf("status" to "deleted", "message" to "Your Mintara Cloud account and data were deleted."))
    }

    post("/api/v1/auth/recover/request") {
        if (!authRateLimiter.allow("recover-req:${extractClientIp(call)}")) {
            return@post call.respond(HttpStatusCode.TooManyRequests, mapOf("error" to "Too many requests"))
        }
        val req = call.receive<AccountRecoveryRequest>()
        val email = req.email.trim().lowercase()
        val tenantId = store.findTenantIdByEmail(email)
            ?: return@post call.respond(
                HttpStatusCode.OK,
                mapOf("status" to "sent_if_exists", "message" to "If that account exists, a recovery code was sent."),
            )
        if (!twoFactor.isDeliveryConfigured) {
            return@post call.respond(
                HttpStatusCode.ServiceUnavailable,
                mapOf("error" to "Email recovery requires SMTP configuration on this server."),
            )
        }
        val challenge = runCatching {
            twoFactor.issueChallenge(TwoFactorScope.ACCOUNT_AUTH, tenantId, email, "Mintara account recovery")
        }.getOrElse {
            return@post call.respond(HttpStatusCode.BadGateway, mapOf("error" to "Failed to send recovery email"))
        }
        call.respond(HttpStatusCode.Accepted, challenge)
    }

    post("/api/v1/auth/recover/confirm") {
        if (!authRateLimiter.allow("recover-confirm:${extractClientIp(call)}")) {
            return@post call.respond(HttpStatusCode.TooManyRequests, mapOf("error" to "Too many requests"))
        }
        val req = call.receive<AccountRecoveryConfirmRequest>()
        if (req.newPassword.length < 8) {
            return@post call.respond(HttpStatusCode.BadRequest, mapOf("error" to "New password must be at least 8 characters"))
        }
        when (val result = twoFactor.verifyChallenge(TwoFactorScope.ACCOUNT_AUTH, req.challengeId, req.code)) {
            is OtpVerifyResult.Rejected -> call.respond(HttpStatusCode.Unauthorized, mapOf("error" to result.reason))
            is OtpVerifyResult.Verified -> {
                if (!store.resetPasswordForTenant(result.subjectId, req.newPassword)) {
                    return@post call.respond(HttpStatusCode.NotFound, mapOf("error" to "Account not found"))
                }
                call.respond(HttpStatusCode.OK, mapOf("status" to "recovered", "message" to "Password updated. You can now sign in."))
            }
        }
    }
}

private fun Route.registerSupportAndTelemetryRoutes(
    store: TenantIsolatedStore,
    config: BackendConfig,
    mailer: TransactionalEmailSender?,
    publicRateLimiter: RequestRateLimiter,
) {

    post("/api/v1/public/support") {
        if (!publicRateLimiter.allow("support:${extractClientIp(call)}")) {
            return@post call.respond(HttpStatusCode.TooManyRequests, mapOf("error" to "Too many requests"))
        }
        val req = call.receive<PublicSupportRequest>()
        val email = req.email.trim()
        val subject = req.subject.trim()
        val message = req.message.trim()
        if (!email.contains("@") || subject.length < 2 || message.length < 5) {
            return@post call.respond(HttpStatusCode.BadRequest, mapOf("error" to "Valid email, subject, and message required"))
        }
        val ticket = store.createSupportTicket(email, subject, message, req.continent)
        val adminEmail = config.adminEmail
        if (mailer != null && !adminEmail.isNullOrBlank()) {
            runCatching {
                mailer.sendEmail(
                    toEmail = adminEmail,
                    subject = "[Mintara Support] ${ticket.subject}",
                    htmlBody = "<p><strong>From:</strong> ${escapeHtml(ticket.email)}</p>" +
                        "<p><strong>Continent:</strong> ${escapeHtml(ticket.continent)}</p>" +
                        "<p>${escapeHtml(ticket.message)}</p>",
                    textBody = "From: ${ticket.email}\nContinent: ${ticket.continent}\n\n${ticket.message}",
                )
            }
        }
        call.respond(HttpStatusCode.Created, ticket)
    }

    post("/api/v1/telemetry/anonymous-crash") {
        if (!publicRateLimiter.allow("crash:${extractClientIp(call)}")) {
            return@post call.respond(HttpStatusCode.TooManyRequests, mapOf("error" to "Too many requests"))
        }
        val req = call.receive<AnonymousCrashTelemetryRequest>()
        if (req.summary.isBlank()) {
            return@post call.respond(HttpStatusCode.BadRequest, mapOf("error" to "Summary required"))
        }
        val saved = store.recordAnonymousCrash(
            appVersion = req.appVersion.take(32),
            platform = req.platform.take(32),
            continentCode = req.continentCode.take(16),
            summary = req.summary.take(240),
        )
        call.respond(HttpStatusCode.Created, mapOf("id" to saved.id, "status" to "recorded"))
    }
}

private fun escapeHtml(raw: String): String =
    raw.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")

private fun renderPageShell(title: String, subtitle: String, bodyHtml: String): String = """
<!doctype html><html lang="en"><head><meta charset="utf-8"/><meta name="viewport" content="width=device-width,initial-scale=1"/>
<title>$title — Mintara</title>
<style>
:root{--bg:#12140e;--card:#1e2118;--ink:#e5e3d8;--muted:#9ea38f;--pri:#b1d18a;--pri-ink:#1f3701;--rad:24px}
*{box-sizing:border-box}body{margin:0;font-family:system-ui,-apple-system,sans-serif;background:var(--bg);color:var(--ink);padding:24px 16px}
.wrap{max-width:640px;margin:0 auto}.card{background:var(--card);border-radius:var(--rad);padding:24px;margin-top:16px}
h1{margin:0;font-size:28px;font-weight:800}.sub{color:var(--muted);margin-top:6px;font-size:15px}
label{display:block;font-size:13px;color:var(--muted);margin:12px 0 6px}
input,textarea,select{width:100%;padding:12px 14px;border-radius:14px;border:1px solid #35392c;background:#151811;color:var(--ink);font-size:15px}
button{margin-top:16px;width:100%;padding:14px;border:0;border-radius:999px;background:var(--pri);color:var(--pri-ink);font-weight:800;font-size:15px;cursor:pointer}
.nav{display:flex;gap:12px;flex-wrap:wrap;margin-top:18px;font-size:13px}.nav a{color:var(--pri);text-decoration:none}
.msg{margin-top:12px;font-size:14px;color:var(--pri)}
</style></head><body><div class="wrap">
<h1>$title</h1><div class="sub">$subtitle</div>
$bodyHtml
<div class="nav"><a href="/privacy">Privacy Policy</a><a href="/account/recover">Recover Account</a><a href="/account/delete">Delete Account</a><a href="/support">Contact Support</a></div>
</div></body></html>
""".trimIndent()

private fun renderPrivacyPolicyHtml(): String = renderPageShell(
    title = "Mintara Privacy Policy",
    subtitle = "Local-first personal finance, commissions, and optional cloud sync",
    bodyHtml = """
<div class="card">
<p><strong>1. Local-First Storage:</strong> Your accounts, ledger transactions, budgets, 3D print estimates, trade evaluations, and debts stay locally on your device.</p>
<p><strong>2. Optional Cloud Account:</strong> Only created if you sign in for public commission links &amp; live chat. We store your email, hashed password (PBKDF2-HMAC-SHA256), and commission data you choose to publish.</p>
<p><strong>3. Anonymous Crash Reports:</strong> Strictly off by default. If you opt in, only app version, platform, coarse continent (never GPS), and redacted error summary are sent.</p>
<p><strong>4. Account Deletion:</strong> You can delete your account anytime in-app (<em>Settings → Account → Delete Account</em>) or on the web at <a href="/account/delete" style="color:var(--pri)">/account/delete</a>.</p>
</div>
""".trimIndent(),
)

private fun renderAccountDeleteHtml(): String = renderPageShell(
    title = "Delete Mintara Account",
    subtitle = "Permanently remove your Mintara Cloud profile, links, submissions, and chat history",
    bodyHtml = """
<div class="card">
<label>Account Email</label><input id="e" type="email" placeholder="you@example.com"/>
<label>Password</label><input id="p" type="password" placeholder="Your password"/>
<button onclick="del()">Delete Account Permanently</button>
<div class="msg" id="m"></div>
</div>
<script>
async function del(){
  const r=await fetch('/api/v1/public/account/delete',{method:'POST',headers:{'Content-Type':'application/json'},body:JSON.stringify({email:e.value,password:p.value})});
  const d=await r.json(); m.textContent=d.message||d.error||('HTTP '+r.status);
}
</script>
""".trimIndent(),
)

private fun renderAccountRecoverHtml(): String = renderPageShell(
    title = "Recover Mintara Account",
    subtitle = "Request an email verification code to reset your password",
    bodyHtml = """
<div class="card">
<label>Account Email</label><input id="e" type="email" placeholder="you@example.com"/>
<button onclick="reqCode()">Send Recovery Code</button>
<div id="step2" style="display:none">
<label>6-Digit Email Code</label><input id="c" placeholder="123456"/>
<label>New Password (8+ chars)</label><input id="np" type="password"/>
<button onclick="confirmRec()">Reset Password</button>
</div>
<div class="msg" id="m"></div>
</div>
<script>
let cid='';
async function reqCode(){
  const r=await fetch('/api/v1/auth/recover/request',{method:'POST',headers:{'Content-Type':'application/json'},body:JSON.stringify({email:e.value})});
  const d=await r.json();
  if(d.challengeId){cid=d.challengeId;step2.style.display='block';m.textContent=d.message||'Code sent.';}
  else{m.textContent=d.message||d.error||('HTTP '+r.status);}
}
async function confirmRec(){
  const r=await fetch('/api/v1/auth/recover/confirm',{method:'POST',headers:{'Content-Type':'application/json'},body:JSON.stringify({challengeId:cid,code:c.value,newPassword:np.value})});
  const d=await r.json(); m.textContent=d.message||d.error||('HTTP '+r.status);
}
</script>
""".trimIndent(),
)

private fun renderSupportHtml(): String = renderPageShell(
    title = "Mintara Support",
    subtitle = "Contact the developer (7_starred_wix) for help, privacy requests, or bug reports",
    bodyHtml = """
<div class="card">
<label>Your Email</label><input id="e" type="email" placeholder="you@example.com"/>
<label>Subject</label><input id="s" placeholder="Account help / Bug report"/>
<label>Message</label><textarea id="msg" rows="4" placeholder="Describe how we can help..."></textarea>
<button onclick="sendSup()">Send Support Request</button>
<div class="msg" id="m"></div>
</div>
<script>
async function sendSup(){
  const r=await fetch('/api/v1/public/support',{method:'POST',headers:{'Content-Type':'application/json'},body:JSON.stringify({email:e.value,subject:s.value,message:msg.value})});
  const d=await r.json(); m.textContent=r.ok?('Ticket #'+d.id+' received!'):(d.error||'Error');
}
</script>
""".trimIndent(),
)
