import React, { useEffect, useState } from 'react';
import {
  CheckSquare,
  Download,
  ExternalLink,
  GitBranch,
  Globe,
  Lock,
  RefreshCw,
  ShieldCheck,
  Smartphone,
  Square,
} from 'lucide-react';

type Lang = 'am' | 'en';

interface ReleaseInfo {
  tagName: string;
  publishedAt: string;
  apkUrl: string;
  apkSizeMb: string;
  downloadCount: number;
}

const COPY = {
  am: {
    brand: 'Autonomous Phone Agent',
    navRelease: 'APK ማውረጃ',
    navWorkflow: 'GitHub Actions',
    navPrivacy: 'የግላዊነት ጥበቃ',
    navDevice: 'Samsung & Tecno',
    ctaDownload: 'APK አውርድ',
    kicker: 'Android 11–16 · Java · GitHub Actions + Vercel',
    title: 'የአንድሮይድ AI ስልክ ረዳት መቆጣጠሪያ እና APK ማውረጃ',
    subtitle:
      'ይህንን ፕሮጀክት ወደ GitHub ስትልክ GitHub Actions በራሱ app-debug.apk ፋይል ይገነባል፤ Vercel ደግሞ ይህን ገጽ አስተናግዶ APK-ውን በቀጥታ እንድታወርድ ያገናኝሃል።',
    repoLabel: 'የGitHub Repository ስም (username/repo)',
    repoPlaceholder: 'ምሳሌ: abebe/autonomous-phone-agent',
    checkBtn: 'Release ፈልግ',
    checking: 'በመፈለግ ላይ...',
    directApkBtn: 'የመጨረሻውን APK አውርድ',
    actionsLink: 'GitHub Actions ክፈት',
    emptyRelease: 'የGitHub username/repo አስገብተህ "Release ፈልግ" የሚለውን ተጫን።',
    releaseReady: 'APK ለማውረድ ዝግጁ ነው',
    versionLabel: 'ስሪት',
    sizeLabel: 'መጠን',
    downloadsLabel: 'ማውረዶች',
    publishedLabel: 'ቀን',
    workflowTitle: '01. ወደ GitHub ከላክህ በኋላ APK እንዴት ይሰራል?',
    workflowSteps: [
      'ከላይ በግራ/ቀኝ ባለው "Push to GitHub" ቁልፍ ይህንን ሙሉ ኮድ ወደ አዲስ GitHub Repository ላከው።',
      'GitHub Repository-ህ ውስጥ .github/workflows/build-apk.yml ስላለ በራሱ Java 17 እና Android SDK 36 አዘጋጅቶ app-debug.apk ይገነባል።',
      'ግንባታው ከ2–3 ደቂቃ በኋላ ሲያልቅ GitHub Releases ላይ app-debug.apk ይወጣል፤ Vercel ላይ ደግሞ ከላይ ባለው ሳጥን ስምህን አስገብተህ በቀጥታ ማውረድ ትችላለህ።',
    ],
    privacyTitle: '02. በኮዱ ውስጥ የተካተቱ የግላዊነት ጥበቃዎች',
    privacyRows: [
      {
        area: 'የባንክ እና የክፍያ አፖች እገዳ',
        detail: 'com.combanketh.mobilebanking (CBE), cn.tydic.ethiopay (Telebirr), bank, wallet, pay, authenticator, settings ሙሉ በሙሉ ይታገዳሉ።',
      },
      {
        area: 'የOTP እና የይለፍ ቃል ስወራ',
        detail: 'isPassword() የሆኑ ሳጥኖች እና ከ4–8 አሃዝ ያላቸው የOTP/PIN ኮዶች ወደ Gemini ከመላካቸው በፊት በስልኩ ላይ ይሰረዛሉ።',
      },
      {
        area: 'ምንም የሶስተኛ ወገን ሰርቨር የለም',
        detail: 'API Key በEncryptedSharedPreferences ተቆልፎ በቀጥታ ወደ Google Gemini HTTPS ብቻ ይገናኛል።',
      },
    ],
    checklistTitle: '03. ስልክህ ላይ ከጫንክ በኋላ ማድረግ ያለብህ (Android 13–16)',
    checklistItems: [
      {
        id: 'restricted',
        title: 'Allow restricted settings አብራ (Android 13–16)',
        desc: 'Settings > Apps > Autonomous Phone Agent > ከላይ በቀኝ (⋮) > Allow restricted settings ተጫን።',
      },
      {
        id: 'accessibility',
        title: 'Accessibility Service አብራ',
        desc: 'አፑን ከፍተህ "1. Enable Accessibility Service" የሚለውን በመጫን Autonomous AI Phone Agent-ን አብራ።',
      },
      {
        id: 'oem',
        title: 'Samsung One UI & Tecno HiOS ባትሪ ቅንብር',
        desc: 'Samsung ላይ Never auto sleeping apps ውስጥ ጨምረው፤ Tecno HiOS ላይ Phone Master > Auto-start management ውስጥ አብራው።',
      },
      {
        id: 'apikey',
        title: 'Gemini API Key አስገባ',
        desc: 'አፑ ውስጥ የግል Gemini API Key-ህን አስገብተህ "Save Key Securely" የሚለውን ተጫን።',
      },
    ],
  },
  en: {
    brand: 'Autonomous Phone Agent',
    navRelease: 'APK Release',
    navWorkflow: 'GitHub Actions',
    navPrivacy: 'Privacy Guard',
    navDevice: 'Samsung & Tecno',
    ctaDownload: 'Download APK',
    kicker: 'Android 11–16 · Java · GitHub Actions + Vercel',
    title: 'Android AI Phone Agent Release & Setup Hub',
    subtitle:
      'Push this repository to GitHub and GitHub Actions automatically compiles app-debug.apk into Releases, while Vercel hosts this companion hub for direct downloads.',
    repoLabel: 'GitHub Repository (owner/repo)',
    repoPlaceholder: 'e.g. username/autonomous-phone-agent',
    checkBtn: 'Check Release',
    checking: 'Checking...',
    directApkBtn: 'Download Latest APK',
    actionsLink: 'Open GitHub Actions',
    emptyRelease: 'Enter your GitHub owner/repo above and click Check Release to inspect the latest APK.',
    releaseReady: 'Latest APK build ready',
    versionLabel: 'Version',
    sizeLabel: 'Size',
    downloadsLabel: 'Downloads',
    publishedLabel: 'Published',
    workflowTitle: '01. How the GitHub Actions + Vercel Pipeline Works',
    workflowSteps: [
      'Push this workspace to GitHub. Both the Android Java project (app/) and this companion web app (src/) live cleanly in the same repository.',
      'GitHub Actions (.github/workflows/build-apk.yml) sets up JDK 17, Android SDK 36, and Gradle 8.11.1 to compile app-debug.apk automatically.',
      'Once the workflow finishes, it publishes app-debug.apk to GitHub Releases. Connect this repo to Vercel to serve this hub and download the APK directly.',
    ],
    privacyTitle: '02. Hardcoded Local Privacy Guardrails',
    privacyRows: [
      {
        area: 'Sensitive App Blacklist',
        detail: 'Immediately blocks screen reading for com.combanketh.mobilebanking (CBE), cn.tydic.ethiopay (Telebirr), bank, wallet, pay, authenticator, and settings.',
      },
      {
        area: 'Password & OTP Redaction',
        detail: 'Masks all isPassword() nodes and 4-to-8 digit OTP/PIN numbers on-device before any prompt reaches the Gemini API.',
      },
      {
        area: 'Zero Cloud Logging',
        detail: 'API keys stay in EncryptedSharedPreferences; network traffic goes strictly via direct HTTPS to Google Gemini.',
      },
    ],
    checklistTitle: '03. Device Setup After Installing APK (Android 13–16)',
    checklistItems: [
      {
        id: 'restricted',
        title: 'Allow restricted settings (Android 13–16)',
        desc: 'Open Settings > Apps > Autonomous Phone Agent > top-right menu (⋮) > Allow restricted settings.',
      },
      {
        id: 'accessibility',
        title: 'Enable Accessibility Service',
        desc: 'Inside the app, tap "1. Enable Accessibility Service" and toggle on Autonomous AI Phone Agent.',
      },
      {
        id: 'oem',
        title: 'Samsung One UI & Tecno HiOS Background Rules',
        desc: 'Add to "Never auto sleeping apps" on Samsung One UI, and enable "Auto-start" in Phone Master on Tecno HiOS.',
      },
      {
        id: 'apikey',
        title: 'Save Personal Gemini API Key',
        desc: 'Paste your Gemini API key inside the Android app and tap "Save Key Securely".',
      },
    ],
  },
} as const;

export default function App() {
  const [lang, setLang] = useState<Lang>('am');
  const [repoInput, setRepoInput] = useState<string>(() => localStorage.getItem('agent_repo') || '');
  const [release, setRelease] = useState<ReleaseInfo | null>(null);
  const [loading, setLoading] = useState(false);
  const [errorMsg, setErrorMsg] = useState('');
  const [checkedSteps, setCheckedSteps] = useState<Record<string, boolean>>(() => {
    try {
      return JSON.parse(localStorage.getItem('agent_setup_checks') || '{}');
    } catch {
      return {};
    }
  });

  const t = COPY[lang];
  const cleanRepo = repoInput.trim().replace(/^https?:\/\/github\.com\//, '').replace(/\.git$/, '').replace(/\/$/, '');
  const fallbackApkUrl = cleanRepo
    ? `https://github.com/${cleanRepo}/releases/latest/download/app-debug.apk`
    : '#workflow';
  const actionsUrl = cleanRepo ? `https://github.com/${cleanRepo}/actions` : 'https://github.com';

  useEffect(() => {
    localStorage.setItem('agent_repo', repoInput);
  }, [repoInput]);

  useEffect(() => {
    localStorage.setItem('agent_setup_checks', JSON.stringify(checkedSteps));
  }, [checkedSteps]);

  async function handleCheckRelease(e: React.FormEvent) {
    e.preventDefault();
    setErrorMsg('');
    setRelease(null);
    if (!cleanRepo.includes('/')) {
      setErrorMsg(lang === 'am' ? 'እባክህ ትክክለኛ username/repo አስገባ።' : 'Please enter a valid owner/repo slug.');
      return;
    }

    setLoading(true);
    try {
      const res = await fetch(`https://api.github.com/repos/${cleanRepo}/releases/latest`);
      if (!res.ok) {
        throw new Error(
          res.status === 404
            ? lang === 'am'
              ? 'Release ገና አልተገኘም። መጀመሪያ GitHub Actions ግንባታው እስኪያልቅ ጠብቅ።'
              : 'No GitHub Release found yet. Wait for the Actions workflow to finish.'
            : `GitHub API (${res.status})`
        );
      }
      const data = await res.json();
      const apkAsset = Array.isArray(data.assets)
        ? data.assets.find((a: { name?: string }) => a.name && a.name.endsWith('.apk'))
        : null;

      if (!apkAsset) {
        throw new Error(
          lang === 'am' ? 'Release ተገኝቷል ግን .apk ፋይል አልተገኘም።' : 'Release exists, but no .apk asset was attached.'
        );
      }

      setRelease({
        tagName: data.tag_name || 'v1.0',
        publishedAt: data.published_at ? new Date(data.published_at).toLocaleDateString() : '-',
        apkUrl: apkAsset.browser_download_url,
        apkSizeMb: `${(apkAsset.size / (1024 * 1024)).toFixed(2)} MB`,
        downloadCount: apkAsset.download_count || 0,
      });
    } catch (err) {
      setErrorMsg(err instanceof Error ? err.message : 'Lookup failed');
    } finally {
      setLoading(false);
    }
  }

  function toggleStep(id: string) {
    setCheckedSteps((prev) => ({ ...prev, [id]: !prev[id] }));
  }

  return (
    <div className="min-h-screen bg-slate-50 text-slate-900">
      {/* Three-Zone Top Bar */}
      <header className="border-b border-slate-200 bg-white">
        <div className="mx-auto flex max-w-6xl items-center justify-between gap-8 px-6 py-4">
          <a href="#top" className="text-base font-bold tracking-tight text-slate-900 whitespace-nowrap shrink-0">
            {t.brand}
          </a>

          <nav className="hidden md:flex items-center gap-6 text-sm font-medium text-slate-600">
            <a href="#release" className="hover:text-slate-900 transition-colors whitespace-nowrap shrink-0">
              {t.navRelease}
            </a>
            <a href="#workflow" className="hover:text-slate-900 transition-colors whitespace-nowrap shrink-0">
              {t.navWorkflow}
            </a>
            <a href="#privacy" className="hover:text-slate-900 transition-colors whitespace-nowrap shrink-0">
              {t.navPrivacy}
            </a>
            <a href="#checklist" className="hover:text-slate-900 transition-colors whitespace-nowrap shrink-0">
              {t.navDevice}
            </a>
          </nav>

          <div className="flex items-center gap-3 shrink-0">
            <a
              href={release ? release.apkUrl : fallbackApkUrl}
              target={cleanRepo ? '_blank' : undefined}
              rel={cleanRepo ? 'noreferrer' : undefined}
              className="inline-flex items-center gap-2 rounded-lg bg-slate-900 px-4 py-2 text-xs font-semibold text-white hover:bg-slate-800 transition-colors whitespace-nowrap shrink-0"
            >
              <Download className="h-3.5 w-3.5" />
              <span>{t.ctaDownload}</span>
            </a>
          </div>
        </div>
      </header>

      <main id="top" className="mx-auto max-w-6xl px-6 py-10 space-y-12">
        {/* Hero & Language Segmented Control */}
        <section id="release" className="grid gap-8 lg:grid-cols-12 items-start">
          <div className="lg:col-span-7 space-y-4">
            <div className="flex flex-wrap items-center justify-between gap-4">
              <p className="text-xs font-medium text-slate-500">{t.kicker}</p>

              <div className="inline-flex items-center rounded-lg bg-slate-200/70 p-1">
                <button
                  type="button"
                  onClick={() => setLang('am')}
                  className={`inline-flex items-center gap-1.5 rounded-md px-3 py-1.5 text-xs font-medium transition-colors whitespace-nowrap shrink-0 ${
                    lang === 'am' ? 'bg-white text-slate-900 shadow-sm' : 'text-slate-600 hover:text-slate-900'
                  }`}
                >
                  <Globe className="h-3.5 w-3.5" />
                  <span>አማርኛ</span>
                </button>
                <button
                  type="button"
                  onClick={() => setLang('en')}
                  className={`rounded-md px-3 py-1.5 text-xs font-medium transition-colors whitespace-nowrap shrink-0 ${
                    lang === 'en' ? 'bg-white text-slate-900 shadow-sm' : 'text-slate-600 hover:text-slate-900'
                  }`}
                >
                  English
                </button>
              </div>
            </div>

            <h1 className="text-3xl sm:text-4xl font-bold tracking-tight text-slate-900 text-balance">
              {t.title}
            </h1>
            <p className="text-base leading-relaxed text-slate-600 max-w-2xl">
              {t.subtitle}
            </p>
          </div>

          {/* Release Connector Card */}
          <div className="lg:col-span-5 rounded-xl border border-slate-200 bg-white p-6">
            <form onSubmit={handleCheckRelease} className="space-y-4">
              <div>
                <label htmlFor="repoSlug" className="block text-sm font-semibold text-slate-800">
                  {t.repoLabel}
                </label>
                <div className="mt-2 flex gap-2">
                  <input
                    id="repoSlug"
                    type="text"
                    value={repoInput}
                    onChange={(e) => setRepoInput(e.target.value)}
                    placeholder={t.repoPlaceholder}
                    className="w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm font-mono text-slate-900 placeholder:text-slate-400 focus:border-slate-900 focus:outline-none"
                  />
                  <button
                    type="submit"
                    disabled={loading}
                    className="inline-flex items-center gap-1.5 rounded-lg bg-slate-900 px-4 py-2 text-xs font-semibold text-white hover:bg-slate-800 disabled:opacity-60 transition-colors whitespace-nowrap shrink-0"
                  >
                    <RefreshCw className={`h-3.5 w-3.5 ${loading ? 'animate-spin' : ''}`} />
                    <span>{loading ? t.checking : t.checkBtn}</span>
                  </button>
                </div>
              </div>

              {errorMsg && (
                <div className="rounded-lg border border-red-200 bg-red-50 px-3 py-2.5 text-xs text-red-700">
                  {errorMsg}
                </div>
              )}

              {release ? (
                <div className="space-y-3 border-t border-slate-100 pt-4">
                  <div className="flex items-center justify-between text-xs font-semibold text-emerald-700">
                    <span className="inline-flex items-center gap-1.5">
                      <ShieldCheck className="h-4 w-4" />
                      {t.releaseReady}
                    </span>
                    <span className="font-mono tabular-nums">{release.tagName}</span>
                  </div>

                  <dl className="grid grid-cols-3 gap-2 text-xs border-y border-slate-100 py-3">
                    <div>
                      <dt className="text-slate-500">{t.sizeLabel}</dt>
                      <dd className="mt-0.5 font-mono font-semibold tabular-nums text-slate-900">{release.apkSizeMb}</dd>
                    </div>
                    <div>
                      <dt className="text-slate-500">{t.downloadsLabel}</dt>
                      <dd className="mt-0.5 font-mono font-semibold tabular-nums text-slate-900">{release.downloadCount}</dd>
                    </div>
                    <div>
                      <dt className="text-slate-500">{t.publishedLabel}</dt>
                      <dd className="mt-0.5 font-mono font-semibold tabular-nums text-slate-900">{release.publishedAt}</dd>
                    </div>
                  </dl>

                  <a
                    href={release.apkUrl}
                    target="_blank"
                    rel="noreferrer"
                    className="flex w-full items-center justify-center gap-2 rounded-lg bg-sky-600 px-4 py-2.5 text-sm font-semibold text-white hover:bg-sky-700 transition-colors"
                  >
                    <Download className="h-4 w-4" />
                    <span>{t.directApkBtn}</span>
                  </a>
                </div>
              ) : (
                <div className="space-y-3 border-t border-slate-100 pt-4">
                  <p className="text-xs text-slate-500">{t.emptyRelease}</p>
                  <div className="flex flex-wrap gap-2">
                    {cleanRepo && (
                      <a
                        href={fallbackApkUrl}
                        target="_blank"
                        rel="noreferrer"
                        className="inline-flex items-center gap-1.5 rounded-lg border border-slate-300 bg-white px-3 py-2 text-xs font-semibold text-slate-800 hover:bg-slate-50 transition-colors"
                      >
                        <Download className="h-3.5 w-3.5" />
                        <span>{t.directApkBtn}</span>
                      </a>
                    )}
                    <a
                      href={actionsUrl}
                      target="_blank"
                      rel="noreferrer"
                      className="inline-flex items-center gap-1.5 rounded-lg border border-slate-300 bg-white px-3 py-2 text-xs font-medium text-slate-700 hover:bg-slate-50 transition-colors"
                    >
                      <GitBranch className="h-3.5 w-3.5" />
                      <span>{t.actionsLink}</span>
                      <ExternalLink className="h-3 w-3" />
                    </a>
                  </div>
                </div>
              )}
            </form>
          </div>
        </section>

        {/* Workflow Section */}
        <section id="workflow" className="border-t border-slate-200 pt-10 space-y-5">
          <h2 className="text-xl font-bold text-slate-900">{t.workflowTitle}</h2>
          <div className="grid gap-6 md:grid-cols-3">
            {t.workflowSteps.map((stepText, idx) => (
              <div key={idx} className="rounded-xl border border-slate-200 bg-white p-5 space-y-2">
                <div className="text-xs font-mono font-semibold text-sky-700 tabular-nums">
                  0{idx + 1}
                </div>
                <p className="text-sm leading-relaxed text-slate-700">{stepText}</p>
              </div>
            ))}
          </div>
        </section>

        {/* Privacy Guardrails Table */}
        <section id="privacy" className="border-t border-slate-200 pt-10 space-y-5">
          <div className="flex items-center gap-2">
            <Lock className="h-5 w-5 text-slate-700" />
            <h2 className="text-xl font-bold text-slate-900">{t.privacyTitle}</h2>
          </div>

          <div className="overflow-hidden rounded-xl border border-slate-200 bg-white">
            <table className="w-full text-left border-collapse">
              <tbody className="divide-y divide-slate-200 text-sm">
                {t.privacyRows.map((row) => (
                  <tr key={row.area} className="hover:bg-slate-50/70">
                    <td className="px-5 py-4 font-semibold text-slate-900 md:w-1/3 align-top">
                      {row.area}
                    </td>
                    <td className="px-5 py-4 text-slate-600 leading-relaxed">
                      {row.detail}
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        </section>

        {/* Device Checklist */}
        <section id="checklist" className="border-t border-slate-200 pt-10 space-y-5">
          <div className="flex items-center gap-2">
            <Smartphone className="h-5 w-5 text-slate-700" />
            <h2 className="text-xl font-bold text-slate-900">{t.checklistTitle}</h2>
          </div>

          <div className="divide-y divide-slate-200 rounded-xl border border-slate-200 bg-white">
            {t.checklistItems.map((item) => {
              const checked = !!checkedSteps[item.id];
              return (
                <button
                  key={item.id}
                  type="button"
                  onClick={() => toggleStep(item.id)}
                  className="flex w-full items-start gap-4 px-5 py-4 text-left hover:bg-slate-50 transition-colors"
                >
                  {checked ? (
                    <CheckSquare className="mt-0.5 h-5 w-5 shrink-0 text-emerald-600" />
                  ) : (
                    <Square className="mt-0.5 h-5 w-5 shrink-0 text-slate-400" />
                  )}
                  <div className="space-y-1">
                    <div className={`text-sm font-semibold ${checked ? 'line-through text-slate-400' : 'text-slate-900'}`}>
                      {item.title}
                    </div>
                    <p className="text-xs leading-relaxed text-slate-600">{item.desc}</p>
                  </div>
                </button>
              );
            })}
          </div>
        </section>
      </main>
    </div>
  );
}
