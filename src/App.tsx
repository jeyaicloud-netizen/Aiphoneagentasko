import React, { useEffect, useState } from 'react';
import {
  Check,
  CheckSquare,
  Copy,
  Download,
  ExternalLink,
  FolderOpen,
  GitBranch,
  Globe,
  Lock,
  RefreshCw,
  Send,
  ShieldCheck,
  Smartphone,
  Square,
} from 'lucide-react';

type Lang = 'am' | 'en';

interface ReleaseInfo {
  repo: string;
  tagName: string;
  publishedAt: string;
  apkUrl: string;
  apkSizeMb: string;
  downloadCount: number;
}

interface RepoOption {
  fullName: string;
  updatedAt: string;
}

const DEFAULT_GITHUB_USER = 'jeyaicloud';

const COPY = {
  am: {
    brand: 'Autonomous Phone Agent',
    navRelease: 'APK ማውረጃ',
    navWorkflow: 'GitHub Actions',
    navPrivacy: 'የግላዊነት ጥበቃ',
    navDevice: 'Samsung & Tecno',
    ctaDownload: 'APK አውርድ',
    kicker: 'Android 11–16 · Java + C++ JNI · Preview Direct Hub',
    title: 'GitHub ሳትገባ APK-ውን ከዚህ Preview በቀጥታ አውርድ',
    subtitle:
      'ይህ ገጽ የGitHub Releases ፋይሎችን በቀጥታ እዚሁ ያመጣልሃል። APK-ውን ከዚህ አውርደህ "Files / Downloads ክፈት" ወይም "ወደ Telegram ላክ" የሚሉትን ቁልፎች በቀጥታ መጠቀም ትችላለህ።',
    repoLabel: 'የGitHub Repository ስም (username/repo)',
    repoPlaceholder: 'ምሳሌ: jeyaicloud/my-agent-repo',
    checkBtn: 'APK ፈልግ',
    checking: 'በመፈለግ ላይ...',
    directApkBtn: '1. APK አውርድ (app-debug.apk)',
    openFilesBtn: '2. File Manager / Downloads ክፈት',
    sendTelegramBtn: 'ወደ Telegram ላክ',
    copyLinkBtn: 'ሊንኩን ቅዳ',
    copiedBtn: 'ተቀድቷል',
    actionsLink: 'GitHub Actions ክፈት',
    detectedReposLabel: 'በ jeyaicloud ስር የተገኙ Repositories (አንዱን ምረጥ)፦',
    emptyRelease: 'ከላይ Repository ምረጥ ወይም ስሙን ጽፈህ "APK ፈልግ" ተጫን።',
    releaseReady: 'APK ለማውረድ ዝግጁ ነው',
    sizeLabel: 'መጠን',
    downloadsLabel: 'ማውረዶች',
    publishedLabel: 'ቀን',
    browserNoticeTitle: 'ጠቃሚ ማሳሰቢያ (ስለ Chrome እና Play Protect)',
    browserNoticeBody:
      'ማንኛውም ድረ-ገጽ በAndroid Chrome ህግ ምክንያት File Manager-ን ወይም Package Installer-ን በራሱ አስገድዶ መክፈት አይችልም። እንዲሁም የመጨረሻው ስክሪንሾትህ እንዳሳየው Downloads ውስጥ ሆኖም Play Protect Accessibility + SMS ያለውን sideloaded APK ያግዳል።',
    workflowTitle: '01. ወደ GitHub ከላክህ በኋላ APK እንዴት ይሰራል?',
    workflowSteps: [
      'ከላይ ባለው "Push to GitHub" ቁልፍ ይህንን ሙሉ ኮድ ወደ GitHub Repository-ህ ላከው።',
      'GitHub Actions (.github/workflows/build-apk.yml) JDK 17, Android SDK 36 እና CMake 3.22.1 ጭኖ app-debug.apk-ን በራሱ ይገነባል።',
      'ግንባታው ሲያልቅ GitHub ሳትገባ እዚሁ Preview ገጽ ላይ Repository-ህን መርጠህ APK-ውን ታወርዳለህ።',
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
        area: 'Native C++ JNI Algebraic Proof',
        detail: 'libagent_crypto_jni.so የውሂብ ሃሽ እና የአልጀብራ ማረጋገጫን በNative C++ ደረጃ ይፈጽማል።',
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
    kicker: 'Android 11–16 · Java + C++ JNI · Preview Direct Hub',
    title: 'Download Your Latest APK Directly From This Preview',
    subtitle:
      'Pulls your latest GitHub Release APK directly onto this screen so you do not have to browse GitHub manually, with quick File Manager and Telegram shortcuts.',
    repoLabel: 'GitHub Repository (owner/repo)',
    repoPlaceholder: 'e.g. jeyaicloud/autonomous-phone-agent',
    checkBtn: 'Find APK',
    checking: 'Checking...',
    directApkBtn: '1. Download APK (app-debug.apk)',
    openFilesBtn: '2. Open Phone Downloads / Files',
    sendTelegramBtn: 'Send to Telegram',
    copyLinkBtn: 'Copy URL',
    copiedBtn: 'Copied',
    actionsLink: 'Open GitHub Actions',
    detectedReposLabel: 'Repositories under jeyaicloud (tap to select):',
    emptyRelease: 'Select a repository above or enter owner/repo and tap Find APK.',
    releaseReady: 'Latest APK ready',
    sizeLabel: 'Size',
    downloadsLabel: 'Downloads',
    publishedLabel: 'Published',
    browserNoticeTitle: 'Android Browser & Play Protect Reality',
    browserNoticeBody:
      'Web pages inside Android Chrome cannot silently auto-launch File Manager or bypass PackageInstaller. Also, as shown in your Downloads screenshot, Play Protect still scans sideloaded APKs combining Accessibility + SMS unless those permissions are narrowed or installed via ADB/Play Store.',
    workflowTitle: '01. How the GitHub Actions + Preview Pipeline Works',
    workflowSteps: [
      'Push this workspace to GitHub. Both the Android Java/C++ project (app/) and this companion web app (src/) live in the same repository.',
      'GitHub Actions (.github/workflows/build-apk.yml) installs JDK 17, Android SDK 36, and CMake 3.22.1 to compile app-debug.apk automatically.',
      'Once built, select your repo right here on the Preview page to download app-debug.apk directly.',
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
        area: 'Native C++ JNI Algebraic Proof',
        detail: 'libagent_crypto_jni.so computes algebraic state hashes and proof validation inside the native C++ layer.',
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
  const [userRepos, setUserRepos] = useState<RepoOption[]>([]);
  const [release, setRelease] = useState<ReleaseInfo | null>(null);
  const [loading, setLoading] = useState(false);
  const [errorMsg, setErrorMsg] = useState('');
  const [copied, setCopied] = useState(false);
  const [downloadStarted, setDownloadStarted] = useState(false);
  const [checkedSteps, setCheckedSteps] = useState<Record<string, boolean>>(() => {
    try {
      return JSON.parse(localStorage.getItem('agent_setup_checks') || '{}');
    } catch {
      return {};
    }
  });

  const t = COPY[lang];
  const cleanRepo = repoInput.trim().replace(/^https?:\/\/github\.com\//, '').replace(/\.git$/, '').replace(/\/$/, '');
  const activeApkUrl = release
    ? release.apkUrl
    : cleanRepo
      ? `https://github.com/${cleanRepo}/releases/latest/download/app-debug.apk`
      : '#release';
  const actionsUrl = cleanRepo ? `https://github.com/${cleanRepo}/actions` : `https://github.com/${DEFAULT_GITHUB_USER}`;
  const telegramShareUrl = cleanRepo
    ? `https://t.me/share/url?url=${encodeURIComponent(activeApkUrl)}&text=${encodeURIComponent('Autonomous Phone Agent APK')}`
    : 'https://t.me';

  useEffect(() => {
    localStorage.setItem('agent_repo', repoInput);
  }, [repoInput]);

  useEffect(() => {
    localStorage.setItem('agent_setup_checks', JSON.stringify(checkedSteps));
  }, [checkedSteps]);

  // Auto-discover public repositories for the user's GitHub handle and fetch latest APK if saved
  useEffect(() => {
    let cancelled = false;
    async function loadUserRepos() {
      try {
        const res = await fetch(`https://api.github.com/users/${DEFAULT_GITHUB_USER}/repos?sort=updated&per_page=8`);
        if (!res.ok) return;
        const list = await res.json();
        if (!Array.isArray(list) || cancelled) return;
        const mapped: RepoOption[] = list.map((r: { full_name: string; updated_at: string }) => ({
          fullName: r.full_name,
          updatedAt: r.updated_at,
        }));
        setUserRepos(mapped);
        if (!repoInput && mapped.length > 0) {
          setRepoInput(mapped[0].fullName);
        }
      } catch {
        // Ignore network errors on initial discovery
      }
    }
    loadUserRepos();
    return () => {
      cancelled = true;
    };
  }, []);

  async function lookupLatestRelease(slug: string) {
    setErrorMsg('');
    setRelease(null);
    setDownloadStarted(false);
    if (!slug.includes('/')) {
      setErrorMsg(lang === 'am' ? 'እባክህ ትክክለኛ username/repo አስገባ።' : 'Please enter a valid owner/repo slug.');
      return;
    }

    setLoading(true);
    try {
      const res = await fetch(`https://api.github.com/repos/${slug}/releases/latest`);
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
        repo: slug,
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

  function handleCheckRelease(e: React.FormEvent) {
    e.preventDefault();
    lookupLatestRelease(cleanRepo);
  }

  function handleTriggerApkDownload() {
    if (!cleanRepo) return;
    setDownloadStarted(true);
  }

  async function handleCopyLink() {
    if (!cleanRepo) return;
    try {
      await navigator.clipboard.writeText(activeApkUrl);
      setCopied(true);
      setTimeout(() => setCopied(false), 2000);
    } catch {
      // Clipboard blocked in some embedded frames
    }
  }

  async function handleShareToTelegram() {
    if (!cleanRepo) return;
    if (navigator.share) {
      try {
        await navigator.share({
          title: 'Autonomous Phone Agent APK',
          text: 'Download app-debug.apk',
          url: activeApkUrl,
        });
        return;
      } catch {
        // Fall through to t.me link
      }
    }
    window.location.href = telegramShareUrl;
  }

  function toggleStep(id: string) {
    setCheckedSteps((prev) => ({ ...prev, [id]: !prev[id] }));
  }

  return (
    <div className="min-h-screen bg-slate-50 text-slate-900">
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
              href={activeApkUrl}
              download="app-debug.apk"
              onClick={handleTriggerApkDownload}
              className="inline-flex items-center gap-2 rounded-lg bg-slate-900 px-4 py-2 text-xs font-semibold text-white hover:bg-slate-800 transition-colors whitespace-nowrap shrink-0"
            >
              <Download className="h-3.5 w-3.5" />
              <span>{t.ctaDownload}</span>
            </a>
          </div>
        </div>
      </header>

      <main id="top" className="mx-auto max-w-6xl px-6 py-10 space-y-12">
        <section id="release" className="grid gap-8 lg:grid-cols-12 items-start">
          <div className="lg:col-span-7 space-y-5">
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

            <div className="rounded-xl border border-amber-200 bg-amber-50/70 p-4 space-y-1.5">
              <p className="text-xs font-semibold text-amber-900">{t.browserNoticeTitle}</p>
              <p className="text-xs leading-relaxed text-amber-800">{t.browserNoticeBody}</p>
            </div>
          </div>

          {/* Direct Release & File Manager Hub Card */}
          <div className="lg:col-span-5 rounded-xl border border-slate-200 bg-white p-6 space-y-4">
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

              {userRepos.length > 0 && (
                <div className="space-y-1.5">
                  <p className="text-xs text-slate-500">{t.detectedReposLabel}</p>
                  <div className="flex flex-wrap gap-1.5">
                    {userRepos.slice(0, 4).map((repo) => (
                      <button
                        key={repo.fullName}
                        type="button"
                        onClick={() => {
                          setRepoInput(repo.fullName);
                          lookupLatestRelease(repo.fullName);
                        }}
                        className={`rounded-md border px-2.5 py-1 text-xs font-mono transition-colors ${
                          cleanRepo === repo.fullName
                            ? 'border-slate-900 bg-slate-900 text-white'
                            : 'border-slate-200 bg-slate-50 text-slate-700 hover:bg-slate-100'
                        }`}
                      >
                        {repo.fullName.replace(`${DEFAULT_GITHUB_USER}/`, '')}
                      </button>
                    ))}
                  </div>
                </div>
              )}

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
                </div>
              ) : (
                <div className="border-t border-slate-100 pt-3">
                  <p className="text-xs text-slate-500">{t.emptyRelease}</p>
                </div>
              )}

              {/* Direct Download + Android File Manager Intent + Telegram Share */}
              <div className="space-y-2.5 pt-1">
                <a
                  href={activeApkUrl}
                  download="app-debug.apk"
                  onClick={handleTriggerApkDownload}
                  className={`flex w-full items-center justify-center gap-2 rounded-lg px-4 py-2.5 text-sm font-semibold text-white transition-colors ${
                    cleanRepo ? 'bg-sky-600 hover:bg-sky-700' : 'bg-slate-400 pointer-events-none'
                  }`}
                >
                  <Download className="h-4 w-4" />
                  <span>{t.directApkBtn}</span>
                </a>

                <div className="grid grid-cols-2 gap-2">
                  <a
                    href="intent:#Intent;action=android.intent.action.VIEW_DOWNLOADS;end"
                    className="inline-flex items-center justify-center gap-1.5 rounded-lg border border-slate-300 bg-white px-3 py-2 text-xs font-semibold text-slate-800 hover:bg-slate-50 transition-colors"
                  >
                    <FolderOpen className="h-3.5 w-3.5 text-sky-600" />
                    <span className="truncate">{t.openFilesBtn}</span>
                  </a>

                  <button
                    type="button"
                    onClick={handleShareToTelegram}
                    disabled={!cleanRepo}
                    className="inline-flex items-center justify-center gap-1.5 rounded-lg border border-slate-300 bg-white px-3 py-2 text-xs font-semibold text-slate-800 hover:bg-slate-50 disabled:opacity-50 transition-colors"
                  >
                    <Send className="h-3.5 w-3.5 text-sky-600" />
                    <span className="truncate">{t.sendTelegramBtn}</span>
                  </button>
                </div>

                {downloadStarted && (
                  <p className="text-xs text-emerald-700 font-medium">
                    {lang === 'am'
                      ? 'ማውረድ ተጀምሯል! ሲጨርስ "2. File Manager / Downloads ክፈት" የሚለውን ንካ።'
                      : 'Download started! Tap "2. Open Phone Downloads / Files" once complete.'}
                  </p>
                )}

                <div className="flex items-center justify-between gap-2 pt-1">
                  <button
                    type="button"
                    onClick={handleCopyLink}
                    disabled={!cleanRepo}
                    className="inline-flex items-center gap-1.5 rounded-lg border border-slate-200 bg-slate-50 px-3 py-1.5 text-xs font-medium text-slate-700 hover:bg-slate-100 disabled:opacity-50 transition-colors"
                  >
                    {copied ? <Check className="h-3.5 w-3.5 text-emerald-600" /> : <Copy className="h-3.5 w-3.5" />}
                    <span>{copied ? t.copiedBtn : t.copyLinkBtn}</span>
                  </button>

                  <a
                    href={actionsUrl}
                    target="_blank"
                    rel="noreferrer"
                    className="inline-flex items-center gap-1.5 rounded-lg border border-slate-200 bg-slate-50 px-3 py-1.5 text-xs font-medium text-slate-700 hover:bg-slate-100 transition-colors"
                  >
                    <GitBranch className="h-3.5 w-3.5" />
                    <span>{t.actionsLink}</span>
                    <ExternalLink className="h-3 w-3" />
                  </a>
                </div>
              </div>
            </form>
          </div>
        </section>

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
