import React, { useEffect, useState } from 'react';
import {
  AlertTriangle,
  Check,
  CheckSquare,
  Copy,
  Download,
  ExternalLink,
  FolderOpen,
  GitBranch,
  Globe,
  Lock,
  MessageSquare,
  Phone,
  Play,
  RefreshCw,
  Send,
  ShieldCheck,
  Smartphone,
  Square,
  X,
} from 'lucide-react';
import { QuantumAiResult, runUnifiedQuantumPipeline } from './quantumEngine';

type Lang = 'am' | 'en';
type Edition = 'direct' | 'standard' | 'full';

interface ReleaseAsset {
  name: string;
  url: string;
  sizeMb: string;
  downloads: number;
}

interface ReleaseInfo {
  repo: string;
  tagName: string;
  publishedAt: string;
  directAsset: ReleaseAsset | null;
  standardAsset: ReleaseAsset | null;
  fullAsset: ReleaseAsset | null;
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
    navQuantum: 'Quantum-AI',
    ctaDownload: 'APK አውርድ',
    kicker: 'Android 11–16 · Java + C++ JNI · Direct, Standard & Full',
    title: 'Call እና SMS በራሱ የሚሰራ Direct APK እና Standard/Full ማውረጃ',
    subtitle:
      '"Direct Edition" (app-direct-debug.apk) ያለ Accessibility እና ያለ RECEIVE_SMS ስልክ ይደውላል እንዲሁም SMS በራሱ ይልካል። Play Protect ካገደህ "Standard" መምረጥ ትችላለህ።',
    editionLabel: 'የAPK አይነት ምረጥ፦',
    directTab: 'Direct (Auto Call + Send)',
    standardTab: 'Standard (Play Protect Safe)',
    fullTab: 'Full (Accessibility + All)',
    directHint:
      'Direct Edition (app-direct-debug.apk): Accessibility እና RECEIVE_SMS የለውም፤ CALL_PHONE + SEND_SMS + READ_CONTACTS ብቻ ስለያዘ Call እና SMS ራሱ ይፈጽማል። (Play Protect ካስጠነቀቀ Standard ምረጥ)።',
    standardHint:
      'Standard Edition (app-standard-debug.apk): Call/SMS/Accessibility ፍቃዶች የሉትም፤ በSafe Intents (Dialer, SMS Composer, Play Store) Play Protect ሳያግደው ይጫናል።',
    fullHint:
      'Full Edition (app-full-debug.apk): ሙሉ የUI Accessibility + Auto SMS Reply + SessionInstaller አለው። በWireless Debugging (adb pair / adb install) ይጫናል።',
    repoLabel: 'የGitHub Repository ስም (username/repo)',
    repoPlaceholder: 'ምሳሌ: jeyaicloud/my-agent-repo',
    checkBtn: 'APK ፈልግ',
    checking: 'በመፈለግ ላይ...',
    directApkBtn: '1. የተመረጠውን APK አውርድ',
    openFilesBtn: '2. File Manager / Downloads ክፈት',
    sendTelegramBtn: 'ወደ Telegram ላክ',
    copyLinkBtn: 'ሊንኩን ቅዳ',
    copiedBtn: 'ተቀድቷል',
    actionsLink: 'GitHub Actions ክፈት',
    detectedReposLabel: 'በ jeyaicloud ስር የተገኙ Repositories (አንዱን ምረጥ)፦',
    emptyRelease: 'ከላይ Repository ምረጥ ወይም ስሙን ጽፈህ "APK ፈልግ" ተጫን።',
    staleStandardWarn:
      'GitHub ላይ ያለው Release የድሮው app-debug.apk ብቻ ነው፤ አዲሱ APK ገና አልተገነባም። መጀመሪያ ይህን አዲስ ኮድ ወደ GitHub Push አድርገህ Actions እስኪያልቅ ጠብቅ።',
    releaseReady: 'APK ለማውረድ ዝግጁ ነው',
    sizeLabel: 'መጠን',
    downloadsLabel: 'ማውረዶች',
    publishedLabel: 'ቀን',
    quantumSectionTitle: '01. Quantum-AI & Crypto System (Call · Send · Install)',
    quantumSectionSubtitle:
      'SHA-256 Base64 Crypto + Qiskit Bell-State (H+CX) + Neural Dot Score አንድ ላይ ተጣምረው ያለ Accessibility እና ያለ ADB በቀጥታ Dialer፣ SMS እና Play Store Install ገጽ ይከፍታሉ።',
    quantumInputLabel: 'ትዕዛዝ ወይም መረጃ ያስገቡ (Call / Send / Install)',
    quantumInputPlaceholder: 'ምሳሌ: Call 0911223344 ወይም Install Telegram',
    quantumGatewayLabel: 'አማራጭ Spring/FastAPI URL (ባዶ ከሆነ በBrowser & Android ይሰራል)',
    quantumRunBtn: 'አስኪድ (Run)',
    quantumRunning: 'በማስላት ላይ...',
    quantumOutputTitle: 'ውጤት (Output)',
    quantumEmptyHint: 'ከላይ ትዕዛዝ ጽፈህ ወይም ከምሳሌዎቹ አንዱን ነክተህ "አስኪድ (Run)" ተጫን።',
    quantumHashLabel: 'SHA-256 Base64 Crypto',
    quantumCountsLabel: 'Quantum Bell Shots (1024)',
    quantumScoreLabel: 'Deep Learning Dot Score',
    quantumModeBrowser: 'Web Crypto + Bell Simulator',
    quantumModeRemote: 'Spring/FastAPI Server',
    quantumActionCall: 'መደወያ ክፈት (Call)',
    quantumActionSms: 'SMS መላኪያ ክፈት (Send)',
    quantumActionInstall: 'Play Store Install ገጽ ክፈት',
    quantumActionUrl: 'ሊንክ ክፈት',
    quantumHonestyNote:
      'ማሳሰቢያ፦ ያለ Accessibility እና ያለ ADB የትኛውም አፕ (Python/Qiskit/SHA-256 ቢኖረውም) በአንድሮይድ ውስጥ ሌላ አፕ ገብቶ "Install" በራሱ መንካት አይችልም፤ ነገር ግን ይህ ሲስተም ቀጥታ የመደወያ፣ የSMS እና የPlay Store መጫኛ ገጹን በ1 ንኪ ያቀርብልሃል።',
    modalTitle: 'የPlay Protect እና የAndroid Sandbox ፍተሻ',
    modalStandardBadge: 'Play Protect: ዝግጁ (Sandbox የተጠበቀ)',
    modalFullBadge: 'Play Protect: Accessibility + SMS እገዳ ሊኖር ይችላል',
    modalStandardDesc:
      'ይህ እትም ወይም Play Store ጭነት Accessibility/SMS ፍቃዶችን ስለማይጠይቅ በAndroid Sandbox ውስጥ Play Protect ሳያግደው በቀጥታ ይጫናል።',
    modalFullDesc:
      'ይህ Full APK (Accessibility + SMS + SessionInstaller API) ከBrowser/Downloads ሲጫን Play Protect ያግደዋል። ያለ USB ገመድ ለመጫን Wireless Debugging (adb pair & adb install) ይጠቀሙ፣ ወይም ያለ Wireless Debugging በቀጥታ ለመጫን Standard ይምረጡ።',
    modalWirelessTitle: 'በWireless Debugging (Wi-Fi ADB) ለመጫን፦',
    modalWirelessCmd: 'adb pair IP:PORT && adb connect IP:PORT && adb install -r app-full-debug.apk',
    modalSwitchStandardBtn: 'ወደ Standard APK ቀይርና አውርድ (Play Protect አያግደውም)',
    modalProceedBtn: 'አሁን አውርድ / Play Store ክፈት',
    modalProceedFullBtn: 'Full APK-ን ለWireless Debugging አውርድ',
    modalCloseBtn: 'ዝጋ',
    workflowTitle: '02. ለምን Standard Edition ከPlay Protect እገዳ ነፃ ሆነ?',
    workflowSteps: [
      'Play Protect ከChrome/Downloads የሚወርድ APK-ን የሚያግደው AndroidManifest.xml ውስጥ Accessibility + SMS ፍቃዶች ሲኖሩት ነው (C++ ሂሳብ/ክሪፕቶ ቢኖርም Manifest ስለሚነበብ ያግደዋል)።',
      'Standard Edition (app-standard-debug.apk) እነዚያን ከፍተኛ ስጋት ፍቃዶች አንስቶ በሰላማዊ Android Intents (ACTION_DIAL, ACTION_SENDTO, market://details, Browser) እና SHA-256 + Native C++ JNI ይሰራል።',
      'ይህንን ኮድ ወደ GitHub Push ስታደርግ GitHub Actions ሁለቱንም (app-standard-debug.apk እና app-full-debug.apk) በአንድ ጊዜ ገንብቶ ይሰጥሃል።',
    ],
    privacyTitle: '03. በኮዱ ውስጥ የተካተቱ የግላዊነት ጥበቃዎች',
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
        area: 'Native C++ JNI Quantum & SHA-256 Engine',
        detail: 'libagent_crypto_jni.so የBell-state 1024-shot simulation, neural dot scoring እና SHA-256 Base64 crypto verification በአንድ ላይ ይፈጽማል።',
      },
    ],
    checklistTitle: '04. ስልክህ ላይ ከጫንክ በኋላ ማድረግ ያለብህ (Android 13–16)',
    checklistItems: [
      {
        id: 'standard',
        title: 'Standard APK (app-standard-debug.apk) አውርደህ ጫን',
        desc: 'Play Protect-ን ማጥፋት ወይም ADB መጠቀም ሳያስፈልግህ በቀጥታ ይጫናል።',
      },
      {
        id: 'oem',
        title: 'Samsung One UI & Tecno HiOS ባትሪ ቅንብር',
        desc: 'Samsung ላይ Never auto sleeping apps ውስጥ ጨምረው፤ Tecno HiOS ላይ Phone Master > Auto-start management ውስጥ አብራው።',
      },
      {
        id: 'apikey',
        title: 'Gemini API Key አስገባ (ወይም Call / Send / Install ቀጥታ ሞክር)',
        desc: 'ቀጥታ Call / Send / Install ትዕዛዞች ያለ API Key-ም ይሰራሉ፤ ለተወሳሰቡ ትዕዛዞች የግል Gemini API Key አስገባ።',
      },
    ],
  },
  en: {
    brand: 'Autonomous Phone Agent',
    navRelease: 'APK Release',
    navWorkflow: 'Architecture',
    navPrivacy: 'Privacy Guard',
    navQuantum: 'Quantum-AI',
    ctaDownload: 'Download APK',
    kicker: 'Android 11–16 · Java + C++ JNI · Direct, Standard & Full',
    title: 'Direct (Auto Call + SMS), Standard & Full APK Hub',
    subtitle:
      'Direct Edition (app-direct-debug.apk) places Calls and sends SMS automatically without Accessibility or RECEIVE_SMS. Use Standard if Play Protect warns on SEND_SMS, or Full for Accessibility UI automation.',
    editionLabel: 'Choose APK Edition:',
    directTab: 'Direct (Auto Call + Send)',
    standardTab: 'Standard (Play Protect Safe)',
    fullTab: 'Full (Accessibility + All)',
    directHint:
      'Direct Edition (app-direct-debug.apk): omits Accessibility and RECEIVE_SMS/READ_SMS; uses CALL_PHONE + SEND_SMS + READ_CONTACTS to call and send SMS automatically.',
    standardHint:
      'Standard Edition (app-standard-debug.apk): omits Call/SMS/Accessibility permissions and runs via Safe Intents (Dialer, SMS Composer, Play Store) so Play Protect allows installation.',
    fullHint:
      'Full Edition (app-full-debug.apk): includes UniversalAgentService (Accessibility), SmsReceiver, and SessionInstaller. Install via Wireless Debugging (adb pair / adb install).',
    repoLabel: 'GitHub Repository (owner/repo)',
    repoPlaceholder: 'e.g. jeyaicloud/autonomous-phone-agent',
    checkBtn: 'Find APK',
    checking: 'Checking...',
    directApkBtn: '1. Download Selected APK',
    openFilesBtn: '2. Open Phone Downloads / Files',
    sendTelegramBtn: 'Send to Telegram',
    copyLinkBtn: 'Copy URL',
    copiedBtn: 'Copied',
    actionsLink: 'Open GitHub Actions',
    detectedReposLabel: 'Repositories under jeyaicloud (tap to select):',
    emptyRelease: 'Select a repository above or enter owner/repo and tap Find APK.',
    staleStandardWarn:
      'The latest GitHub Release only contains the legacy app-debug.apk; this edition has not been built yet. Push this updated code to GitHub and wait for Actions to finish.',
    releaseReady: 'Release assets ready',
    sizeLabel: 'Size',
    downloadsLabel: 'Downloads',
    publishedLabel: 'Published',
    quantumSectionTitle: '01. Quantum-AI & Crypto System (Call · Send · Install)',
    quantumSectionSubtitle:
      'Combines SHA-256 Base64 Crypto, a 2-qubit Qiskit Bell-State (H+CX) simulator, and Deep Learning dot-product scoring to launch Call, SMS, and Play Store Install Intents without Accessibility or ADB.',
    quantumInputLabel: 'Enter command or query (Call / Send / Install)',
    quantumInputPlaceholder: 'e.g. Call 0911223344 or Install Telegram',
    quantumGatewayLabel: 'Optional Spring/FastAPI URL (leave blank to run locally in browser)',
    quantumRunBtn: 'Run',
    quantumRunning: 'Computing...',
    quantumOutputTitle: 'Execution Output',
    quantumEmptyHint: 'Enter a command above or pick a quick preset and click Run.',
    quantumHashLabel: 'SHA-256 Base64 Crypto',
    quantumCountsLabel: 'Quantum Bell Shots (1024)',
    quantumScoreLabel: 'Deep Learning Dot Score',
    quantumModeBrowser: 'Web Crypto + Bell Simulator',
    quantumModeRemote: 'Spring/FastAPI Server',
    quantumActionCall: 'Open Dialer (Call)',
    quantumActionSms: 'Open SMS Composer (Send)',
    quantumActionInstall: 'Open Play Store Install Page',
    quantumActionUrl: 'Open URL',
    quantumHonestyNote:
      'Note: Without Accessibility or ADB, Android security prevents any app (regardless of Python/Qiskit/SHA-256) from silently tapping "Install" inside Play Store. Instead, this unified flow opens the exact dialer, SMS composer, and Play Store app page in one tap.',
    modalTitle: 'Play Protect & Android Sandbox Preflight',
    modalStandardBadge: 'Play Protect: Safe for Direct Sandbox Install',
    modalFullBadge: 'Play Protect: Accessibility + SMS Block Expected',
    modalStandardDesc:
      'This target contains no Accessibility or SMS manifest permissions, so Android Sandbox and Play Protect allow direct installation without disabling protection.',
    modalFullDesc:
      'This Full APK (Accessibility + SMS + SessionInstaller API) is blocked on direct browser/Downloads sideloading by Play Protect. Install via Android Wireless Debugging (no USB cable needed), or switch to Standard for direct install.',
    modalWirelessTitle: 'Wireless Debugging (Wi-Fi ADB) Command:',
    modalWirelessCmd: 'adb pair IP:PORT && adb connect IP:PORT && adb install -r app-full-debug.apk',
    modalSwitchStandardBtn: 'Switch to Standard APK & Download (Play-Protect Safe)',
    modalProceedBtn: 'Continue Download / Open Play Store',
    modalProceedFullBtn: 'Download Full APK for Wireless Debugging',
    modalCloseBtn: 'Close',
    workflowTitle: '02. Why Standard Edition Avoids the Play Protect Block',
    workflowSteps: [
      'Play Protect scans AndroidManifest.xml inside sideloaded APKs and blocks Accessibility + SMS combinations regardless of C++ code inside the APK.',
      'Standard Edition (app-standard-debug.apk) removes those restricted manifest permissions and runs Gemini AI + SHA-256 + Bell-State JNI + safe Android Intents instead.',
      'Push this repository to GitHub and GitHub Actions compiles both app-standard-debug.apk and app-full-debug.apk into Releases automatically.',
    ],
    privacyTitle: '03. Hardcoded Local Privacy Guardrails',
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
        area: 'Native C++ JNI Quantum & SHA-256 Engine',
        detail: 'libagent_crypto_jni.so executes 1024-shot Bell-state simulation, neural dot scoring, and SHA-256 Base64 verification.',
      },
    ],
    checklistTitle: '04. Device Setup After Installing APK (Android 13–16)',
    checklistItems: [
      {
        id: 'standard',
        title: 'Install Standard Edition (app-standard-debug.apk)',
        desc: 'Installs directly without turning off Play Protect or requiring ADB.',
      },
      {
        id: 'oem',
        title: 'Samsung One UI & Tecno HiOS Background Rules',
        desc: 'Add to "Never auto sleeping apps" on Samsung One UI, and enable "Auto-start" in Phone Master on Tecno HiOS.',
      },
      {
        id: 'apikey',
        title: 'Save Gemini API Key (or run Call / Send / Install directly)',
        desc: 'Direct Call, Send, and Install commands run offline without an API key; add your Gemini API key for natural-language goals.',
      },
    ],
  },
} as const;

export default function App() {
  const [lang, setLang] = useState<Lang>('am');
  const [edition, setEdition] = useState<Edition>('direct');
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
  const [quantumInput, setQuantumInput] = useState('Install Telegram');
  const [gatewayUrl, setGatewayUrl] = useState('');
  const [quantumRunning, setQuantumRunning] = useState(false);
  const [quantumResult, setQuantumResult] = useState<QuantumAiResult | null>(null);
  const [installModal, setInstallModal] = useState<{
    open: boolean;
    mode: 'apk-standard' | 'apk-full' | 'playstore';
    targetLabel: string;
    launchUrl: string;
    fallbackUrl?: string;
    verification: QuantumAiResult | null;
  }>({
    open: false,
    mode: 'apk-standard',
    targetLabel: '',
    launchUrl: '',
    verification: null,
  });

  const t = COPY[lang];
  const cleanRepo = repoInput.trim().replace(/^https?:\/\/github\.com\//, '').replace(/\.git$/, '').replace(/\/$/, '');
  const expectedFilename =
    edition === 'direct'
      ? 'app-direct-debug.apk'
      : edition === 'standard'
        ? 'app-standard-debug.apk'
        : 'app-full-debug.apk';
  const selectedAsset = release
    ? edition === 'direct'
      ? release.directAsset
      : edition === 'standard'
        ? release.standardAsset
        : release.fullAsset
    : null;
  const isStaleOldRelease = Boolean(
    release && ((edition === 'standard' && !release.standardAsset) || (edition === 'direct' && !release.directAsset))
  );
  const activeApkUrl = selectedAsset
    ? selectedAsset.url
    : cleanRepo
      ? `https://github.com/${cleanRepo}/releases/latest/download/${expectedFilename}`
      : '#release';
  const actionsUrl = cleanRepo ? `https://github.com/${cleanRepo}/actions` : `https://github.com/${DEFAULT_GITHUB_USER}`;
  const telegramShareUrl = cleanRepo
    ? `https://t.me/share/url?url=${encodeURIComponent(activeApkUrl)}&text=${encodeURIComponent(`Autonomous Phone Agent (${expectedFilename})`)}`
    : 'https://t.me';

  useEffect(() => {
    localStorage.setItem('agent_repo', repoInput);
  }, [repoInput]);

  useEffect(() => {
    localStorage.setItem('agent_setup_checks', JSON.stringify(checkedSteps));
  }, [checkedSteps]);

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
        const initialSlug = repoInput.trim() || (mapped.length > 0 ? mapped[0].fullName : '');
        if (!repoInput && initialSlug) {
          setRepoInput(initialSlug);
        }
        if (initialSlug.includes('/') && !cancelled) {
          lookupLatestRelease(initialSlug);
        }
      } catch {
        // Ignore discovery network failures
      }
    }
    loadUserRepos();
    return () => {
      cancelled = true;
    };
  }, []);

  useEffect(() => {
    if (!installModal.open) return;
    function onKeyDown(e: KeyboardEvent) {
      if (e.key === 'Escape') {
        setInstallModal((prev) => ({ ...prev, open: false }));
      }
    }
    window.addEventListener('keydown', onKeyDown);
    return () => window.removeEventListener('keydown', onKeyDown);
  }, [installModal.open]);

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
      const assets: Array<{ name: string; browser_download_url: string; size: number; download_count: number }> =
        Array.isArray(data.assets) ? data.assets : [];

      const toAsset = (a?: { name: string; browser_download_url: string; size: number; download_count: number }): ReleaseAsset | null =>
        a
          ? {
              name: a.name,
              url: a.browser_download_url,
              sizeMb: `${(a.size / (1024 * 1024)).toFixed(2)} MB`,
              downloads: a.download_count || 0,
            }
          : null;

      const direct = assets.find((a) => a.name.includes('direct') && a.name.endsWith('.apk'));
      const standard = assets.find((a) => a.name.includes('standard') && a.name.endsWith('.apk'));
      const full = assets.find((a) => (a.name.includes('full') || a.name === 'app-debug.apk') && a.name.endsWith('.apk'));

      if (!direct && !standard && !full) {
        throw new Error(
          lang === 'am' ? 'Release ተገኝቷል ግን .apk ፋይል አልተገኘም።' : 'Release exists, but no .apk asset was attached.'
        );
      }

      setRelease({
        repo: slug,
        tagName: data.tag_name || 'v1.2',
        publishedAt: data.published_at ? new Date(data.published_at).toLocaleDateString() : '-',
        directAsset: toAsset(direct),
        standardAsset: toAsset(standard),
        fullAsset: toAsset(full),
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

  async function openInstallSandboxPopup(
    mode: 'apk-standard' | 'apk-full' | 'playstore',
    targetLabel: string,
    launchUrl: string,
    fallbackUrl?: string
  ) {
    const verification = await runUnifiedQuantumPipeline(`Install ${targetLabel}`, gatewayUrl);
    setInstallModal({
      open: true,
      mode,
      targetLabel,
      launchUrl,
      fallbackUrl,
      verification,
    });
  }

  function handleTriggerApkDownload(e?: React.MouseEvent) {
    if (!cleanRepo) return;
    if (e) {
      e.preventDefault();
    }
    const targetName = selectedAsset?.name || expectedFilename;
    openInstallSandboxPopup(
      edition === 'full' ? 'apk-full' : 'apk-standard',
      targetName,
      activeApkUrl
    );
  }

  function confirmApkDownloadUrl(url: string, filename: string) {
    setDownloadStarted(true);
    const a = document.createElement('a');
    a.href = url;
    a.download = filename;
    document.body.appendChild(a);
    a.click();
    document.body.removeChild(a);
    setInstallModal((prev) => ({ ...prev, open: false }));
  }

  async function handleCopyLink() {
    if (!cleanRepo) return;
    try {
      await navigator.clipboard.writeText(activeApkUrl);
      setCopied(true);
      setTimeout(() => setCopied(false), 2000);
    } catch {
      // Clipboard blocked in embedded frames
    }
  }

  function toggleStep(id: string) {
    setCheckedSteps((prev) => ({ ...prev, [id]: !prev[id] }));
  }

  async function executeQuantumSystem(overridePrompt?: string) {
    const query = (overridePrompt ?? quantumInput).trim();
    if (!query) return;
    if (overridePrompt) {
      setQuantumInput(overridePrompt);
    }
    setQuantumRunning(true);
    try {
      const res = await runUnifiedQuantumPipeline(query, gatewayUrl);
      setQuantumResult(res);
    } finally {
      setQuantumRunning(false);
    }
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
            <a href="#quantum" className="hover:text-slate-900 transition-colors whitespace-nowrap shrink-0">
              {t.navQuantum}
            </a>
            <a href="#workflow" className="hover:text-slate-900 transition-colors whitespace-nowrap shrink-0">
              {t.navWorkflow}
            </a>
            <a href="#privacy" className="hover:text-slate-900 transition-colors whitespace-nowrap shrink-0">
              {t.navPrivacy}
            </a>
          </nav>

          <div className="flex items-center gap-3 shrink-0">
            <a
              href={activeApkUrl}
              download={selectedAsset?.name || expectedFilename}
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

            {/* Edition Switcher */}
            <div className="rounded-xl border border-slate-200 bg-white p-4 space-y-3">
              <div className="flex flex-wrap items-center justify-between gap-2">
                <span className="text-xs font-semibold text-slate-800">{t.editionLabel}</span>
                <div className="inline-flex flex-wrap items-center rounded-lg bg-slate-100 p-1 gap-1">
                  <button
                    type="button"
                    onClick={() => setEdition('direct')}
                    className={`rounded-md px-3 py-1.5 text-xs font-semibold transition-colors whitespace-nowrap shrink-0 ${
                      edition === 'direct'
                        ? 'bg-emerald-600 text-white shadow-sm'
                        : 'text-slate-600 hover:text-slate-900'
                    }`}
                  >
                    {t.directTab}
                  </button>
                  <button
                    type="button"
                    onClick={() => setEdition('standard')}
                    className={`rounded-md px-3 py-1.5 text-xs font-semibold transition-colors whitespace-nowrap shrink-0 ${
                      edition === 'standard'
                        ? 'bg-sky-600 text-white shadow-sm'
                        : 'text-slate-600 hover:text-slate-900'
                    }`}
                  >
                    {t.standardTab}
                  </button>
                  <button
                    type="button"
                    onClick={() => setEdition('full')}
                    className={`rounded-md px-3 py-1.5 text-xs font-semibold transition-colors whitespace-nowrap shrink-0 ${
                      edition === 'full'
                        ? 'bg-slate-900 text-white shadow-sm'
                        : 'text-slate-600 hover:text-slate-900'
                    }`}
                  >
                    {t.fullTab}
                  </button>
                </div>
              </div>
              <p className="text-xs leading-relaxed text-slate-600">
                {edition === 'direct' ? t.directHint : edition === 'standard' ? t.standardHint : t.fullHint}
              </p>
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

              {isStaleOldRelease ? (
                <div className="rounded-lg border border-amber-200 bg-amber-50 px-3 py-2.5 text-xs text-amber-800">
                  {t.staleStandardWarn}
                </div>
              ) : release && selectedAsset ? (
                <div className="space-y-3 border-t border-slate-100 pt-4">
                  <div className="flex items-center justify-between text-xs font-semibold text-emerald-700">
                    <span className="inline-flex items-center gap-1.5">
                      <ShieldCheck className="h-4 w-4" />
                      {selectedAsset.name}
                    </span>
                    <span className="font-mono tabular-nums">{release.tagName}</span>
                  </div>

                  <dl className="grid grid-cols-3 gap-2 text-xs border-y border-slate-100 py-3">
                    <div>
                      <dt className="text-slate-500">{t.sizeLabel}</dt>
                      <dd className="mt-0.5 font-mono font-semibold tabular-nums text-slate-900">{selectedAsset.sizeMb}</dd>
                    </div>
                    <div>
                      <dt className="text-slate-500">{t.downloadsLabel}</dt>
                      <dd className="mt-0.5 font-mono font-semibold tabular-nums text-slate-900">{selectedAsset.downloads}</dd>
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

              <div className="space-y-2.5 pt-1">
                <a
                  href={activeApkUrl}
                  download={selectedAsset?.name || expectedFilename}
                  onClick={handleTriggerApkDownload}
                  className={`flex w-full items-center justify-center gap-2 rounded-lg px-4 py-2.5 text-sm font-semibold text-white transition-colors ${
                    cleanRepo && !isStaleOldRelease
                      ? edition === 'direct'
                        ? 'bg-emerald-600 hover:bg-emerald-700'
                        : edition === 'standard'
                          ? 'bg-sky-600 hover:bg-sky-700'
                          : 'bg-slate-900 hover:bg-slate-800'
                      : 'bg-slate-400 pointer-events-none'
                  }`}
                >
                  <Download className="h-4 w-4" />
                  <span>{t.directApkBtn} ({selectedAsset?.name || expectedFilename})</span>
                </a>

                <div className="grid grid-cols-2 gap-2">
                  <a
                    href="intent:#Intent;action=android.intent.action.VIEW_DOWNLOADS;end"
                    className="inline-flex items-center justify-center gap-1.5 rounded-lg border border-slate-300 bg-white px-3 py-2 text-xs font-semibold text-slate-800 hover:bg-slate-50 transition-colors"
                  >
                    <FolderOpen className="h-3.5 w-3.5 text-sky-600" />
                    <span className="truncate">{t.openFilesBtn}</span>
                  </a>

                  <a
                    href={telegramShareUrl}
                    target="_blank"
                    rel="noopener noreferrer"
                    className={`inline-flex items-center justify-center gap-1.5 rounded-lg border border-slate-300 bg-white px-3 py-2 text-xs font-semibold text-slate-800 hover:bg-slate-50 transition-colors ${
                      !cleanRepo || isStaleOldRelease ? 'opacity-50 pointer-events-none' : ''
                    }`}
                  >
                    <Send className="h-3.5 w-3.5 text-sky-600" />
                    <span className="truncate">{t.sendTelegramBtn}</span>
                  </a>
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

        <section id="quantum" className="border-t border-slate-200 pt-10 space-y-5">
          <div className="space-y-2 max-w-3xl">
            <h2 className="text-xl font-bold text-slate-900">{t.quantumSectionTitle}</h2>
            <p className="text-sm leading-relaxed text-slate-600">{t.quantumSectionSubtitle}</p>
          </div>

          <div className="grid gap-8 lg:grid-cols-12 items-start">
            <div className="lg:col-span-6 rounded-xl border border-slate-200 bg-white p-6 space-y-4">
              <div className="flex flex-wrap gap-2">
                <button
                  type="button"
                  onClick={() => executeQuantumSystem('Call 0911223344')}
                  className="inline-flex items-center gap-1.5 rounded-lg border border-slate-200 bg-slate-50 px-3 py-1.5 text-xs font-semibold text-slate-800 hover:bg-slate-100 transition-colors whitespace-nowrap"
                >
                  <Phone className="h-3.5 w-3.5 text-emerald-600" />
                  <span>Call 0911223344</span>
                </button>
                <button
                  type="button"
                  onClick={() => executeQuantumSystem('Send 0911223344 Selam endet neh')}
                  className="inline-flex items-center gap-1.5 rounded-lg border border-slate-200 bg-slate-50 px-3 py-1.5 text-xs font-semibold text-slate-800 hover:bg-slate-100 transition-colors whitespace-nowrap"
                >
                  <MessageSquare className="h-3.5 w-3.5 text-sky-600" />
                  <span>Send SMS</span>
                </button>
                <button
                  type="button"
                  onClick={() => executeQuantumSystem('Install Telegram')}
                  className="inline-flex items-center gap-1.5 rounded-lg border border-slate-200 bg-slate-50 px-3 py-1.5 text-xs font-semibold text-slate-800 hover:bg-slate-100 transition-colors whitespace-nowrap"
                >
                  <Download className="h-3.5 w-3.5 text-slate-700" />
                  <span>Install Telegram</span>
                </button>
              </div>

              <div>
                <label htmlFor="quantumInput" className="block text-sm font-semibold text-slate-800">
                  {t.quantumInputLabel}
                </label>
                <div className="mt-2 flex gap-2">
                  <input
                    id="quantumInput"
                    type="text"
                    value={quantumInput}
                    onChange={(e) => setQuantumInput(e.target.value)}
                    placeholder={t.quantumInputPlaceholder}
                    className="w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm text-slate-900 placeholder:text-slate-400 focus:border-slate-900 focus:outline-none"
                  />
                  <button
                    type="button"
                    onClick={() => executeQuantumSystem()}
                    disabled={quantumRunning || !quantumInput.trim()}
                    className="inline-flex items-center gap-1.5 rounded-lg bg-slate-900 px-4 py-2 text-xs font-semibold text-white hover:bg-slate-800 disabled:opacity-60 transition-colors whitespace-nowrap shrink-0"
                  >
                    <Play className="h-3.5 w-3.5" />
                    <span>{quantumRunning ? t.quantumRunning : t.quantumRunBtn}</span>
                  </button>
                </div>
              </div>

              <div>
                <label htmlFor="gatewayUrl" className="block text-xs font-medium text-slate-600">
                  {t.quantumGatewayLabel}
                </label>
                <input
                  id="gatewayUrl"
                  type="url"
                  value={gatewayUrl}
                  onChange={(e) => setGatewayUrl(e.target.value)}
                  placeholder="http://localhost:8080/process"
                  className="mt-1.5 w-full rounded-lg border border-slate-200 bg-slate-50 px-3 py-2 text-xs font-mono text-slate-800 placeholder:text-slate-400 focus:border-slate-900 focus:bg-white focus:outline-none"
                />
              </div>

              <p className="text-xs leading-relaxed text-slate-500 border-t border-slate-100 pt-3">
                {t.quantumHonestyNote}
              </p>
            </div>

            <div className="lg:col-span-6 rounded-xl border border-slate-200 bg-white p-6 space-y-4">
              <div className="flex items-center justify-between border-b border-slate-100 pb-3">
                <h3 className="text-sm font-bold text-slate-900">{t.quantumOutputTitle}</h3>
                {quantumResult && (
                  <span className="text-xs font-mono text-slate-500">
                    {quantumResult.source === 'remote' ? t.quantumModeRemote : t.quantumModeBrowser}
                  </span>
                )}
              </div>

              {quantumResult ? (
                <div className="space-y-4">
                  <p className="text-sm font-semibold text-emerald-700 leading-relaxed font-mono tabular-nums">
                    {quantumResult.finalAnswer}
                  </p>

                  <dl className="grid gap-3 sm:grid-cols-3 border-y border-slate-100 py-3 text-xs">
                    <div>
                      <dt className="text-slate-500">{t.quantumScoreLabel}</dt>
                      <dd className="mt-1 font-mono font-semibold text-slate-900 tabular-nums">
                        {quantumResult.aiScore.toFixed(2)}
                      </dd>
                    </div>
                    <div>
                      <dt className="text-slate-500">{t.quantumCountsLabel}</dt>
                      <dd className="mt-1 font-mono font-semibold text-slate-900 tabular-nums">
                        00: {quantumResult.quantumCounts['00']} · 11: {quantumResult.quantumCounts['11']}
                      </dd>
                    </div>
                    <div>
                      <dt className="text-slate-500">{t.quantumHashLabel}</dt>
                      <dd className="mt-1 font-mono text-slate-800 truncate" title={quantumResult.sha256Base64}>
                        {quantumResult.sha256Base64}
                      </dd>
                    </div>
                  </dl>

                  {quantumResult.action.launchUrl && (
                    <div className="flex flex-wrap gap-2">
                      {quantumResult.action.kind === 'INSTALL' ? (
                        <button
                          type="button"
                          onClick={() =>
                            openInstallSandboxPopup(
                              'playstore',
                              quantumResult.action.target,
                              quantumResult.action.launchUrl,
                              quantumResult.action.playWebUrl
                            )
                          }
                          className="inline-flex items-center gap-2 rounded-lg bg-emerald-600 px-4 py-2 text-xs font-semibold text-white hover:bg-emerald-700 transition-colors whitespace-nowrap"
                        >
                          <Download className="h-3.5 w-3.5" />
                          <span>{`${t.quantumActionInstall}: ${quantumResult.action.target}`}</span>
                        </button>
                      ) : (
                        <a
                          href={quantumResult.action.launchUrl}
                          className="inline-flex items-center gap-2 rounded-lg bg-emerald-600 px-4 py-2 text-xs font-semibold text-white hover:bg-emerald-700 transition-colors whitespace-nowrap"
                        >
                          {quantumResult.action.kind === 'CALL' && <Phone className="h-3.5 w-3.5" />}
                          {quantumResult.action.kind === 'SEND_SMS' && <MessageSquare className="h-3.5 w-3.5" />}
                          <span>
                            {quantumResult.action.kind === 'CALL'
                              ? `${t.quantumActionCall}: ${quantumResult.action.target}`
                              : quantumResult.action.kind === 'SEND_SMS'
                                ? `${t.quantumActionSms}: ${quantumResult.action.target}`
                                : t.quantumActionUrl}
                          </span>
                        </a>
                      )}

                      {quantumResult.action.playWebUrl && (
                        <a
                          href={quantumResult.action.playWebUrl}
                          target="_blank"
                          rel="noreferrer"
                          className="inline-flex items-center gap-1.5 rounded-lg border border-slate-300 bg-white px-3 py-2 text-xs font-semibold text-slate-800 hover:bg-slate-50 transition-colors whitespace-nowrap"
                        >
                          <ExternalLink className="h-3.5 w-3.5" />
                          <span>Play Store Web</span>
                        </a>
                      )}
                    </div>
                  )}
                </div>
              ) : (
                <p className="text-xs text-slate-500 py-4">{t.quantumEmptyHint}</p>
              )}
            </div>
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

      {installModal.open && (
        <div
          role="dialog"
          aria-modal="true"
          aria-labelledby="install-sandbox-title"
          className="fixed inset-0 z-50 flex items-center justify-center bg-slate-900/50 p-4"
          onClick={() => setInstallModal((prev) => ({ ...prev, open: false }))}
        >
          <div
            className="w-full max-w-lg rounded-xl border border-slate-200 bg-white p-6 space-y-4 shadow-xl"
            onClick={(e) => e.stopPropagation()}
          >
            <div className="flex items-start justify-between gap-4 border-b border-slate-100 pb-3">
              <div className="space-y-1">
                <h3 id="install-sandbox-title" className="text-base font-bold text-slate-900">
                  {t.modalTitle}
                </h3>
                <p className="text-xs font-mono text-slate-500">{installModal.targetLabel}</p>
              </div>
              <button
                type="button"
                aria-label={t.modalCloseBtn}
                onClick={() => setInstallModal((prev) => ({ ...prev, open: false }))}
                className="rounded-lg p-1.5 text-slate-500 hover:bg-slate-100 hover:text-slate-900 transition-colors"
              >
                <X className="h-4 w-4" />
              </button>
            </div>

            <div className="space-y-2">
              <div
                className={`flex items-center gap-2 text-xs font-semibold ${
                  installModal.mode === 'apk-full' ? 'text-amber-700' : 'text-emerald-700'
                }`}
              >
                {installModal.mode === 'apk-full' ? (
                  <AlertTriangle className="h-4 w-4 shrink-0" />
                ) : (
                  <ShieldCheck className="h-4 w-4 shrink-0" />
                )}
                <span>
                  {installModal.mode === 'apk-full' ? t.modalFullBadge : t.modalStandardBadge}
                </span>
              </div>
              <p className="text-xs leading-relaxed text-slate-600">
                {installModal.mode === 'apk-full' ? t.modalFullDesc : t.modalStandardDesc}
              </p>
              {installModal.mode === 'apk-full' && (
                <div className="space-y-1 pt-1">
                  <p className="text-xs font-semibold text-slate-800">{t.modalWirelessTitle}</p>
                  <code className="block rounded-lg bg-slate-100 px-3 py-2 text-xs font-mono text-slate-900 break-all">
                    {t.modalWirelessCmd}
                  </code>
                </div>
              )}
            </div>

            {installModal.verification && (
              <dl className="grid grid-cols-3 gap-3 border-y border-slate-100 py-3 text-xs">
                <div>
                  <dt className="text-slate-500">{t.quantumScoreLabel}</dt>
                  <dd className="mt-0.5 font-mono font-semibold text-slate-900 tabular-nums">
                    {installModal.verification.aiScore.toFixed(2)}
                  </dd>
                </div>
                <div>
                  <dt className="text-slate-500">{t.quantumCountsLabel}</dt>
                  <dd className="mt-0.5 font-mono font-semibold text-slate-900 tabular-nums">
                    00:{installModal.verification.quantumCounts['00']} · 11:{installModal.verification.quantumCounts['11']}
                  </dd>
                </div>
                <div>
                  <dt className="text-slate-500">{t.quantumHashLabel}</dt>
                  <dd className="mt-0.5 font-mono text-slate-800 truncate" title={installModal.verification.sha256Base64}>
                    {installModal.verification.sha256Base64}
                  </dd>
                </div>
              </dl>
            )}

            <div className="flex flex-col gap-2 pt-1">
              {installModal.mode === 'apk-full' && cleanRepo ? (
                <>
                  <button
                    type="button"
                    onClick={() => {
                      setEdition('standard');
                      const stdUrl =
                        release?.standardAsset?.url ||
                        `https://github.com/${cleanRepo}/releases/latest/download/app-standard-debug.apk`;
                      confirmApkDownloadUrl(stdUrl, release?.standardAsset?.name || 'app-standard-debug.apk');
                    }}
                    className="inline-flex w-full items-center justify-center gap-2 rounded-lg bg-emerald-600 px-4 py-2.5 text-xs font-semibold text-white hover:bg-emerald-700 transition-colors"
                  >
                    <ShieldCheck className="h-4 w-4" />
                    <span>{t.modalSwitchStandardBtn}</span>
                  </button>
                  <button
                    type="button"
                    onClick={() =>
                      confirmApkDownloadUrl(installModal.launchUrl, installModal.targetLabel)
                    }
                    className="inline-flex w-full items-center justify-center gap-2 rounded-lg border border-slate-300 bg-white px-4 py-2 text-xs font-semibold text-slate-800 hover:bg-slate-50 transition-colors"
                  >
                    <Download className="h-3.5 w-3.5" />
                    <span>{t.modalProceedFullBtn}</span>
                  </button>
                </>
              ) : installModal.mode === 'playstore' ? (
                <div className="flex flex-wrap gap-2">
                  <a
                    href={installModal.launchUrl}
                    onClick={() => setInstallModal((prev) => ({ ...prev, open: false }))}
                    className="inline-flex flex-1 items-center justify-center gap-2 rounded-lg bg-emerald-600 px-4 py-2.5 text-xs font-semibold text-white hover:bg-emerald-700 transition-colors whitespace-nowrap"
                  >
                    <Download className="h-3.5 w-3.5" />
                    <span>{t.modalProceedBtn}</span>
                  </a>
                  {installModal.fallbackUrl && (
                    <a
                      href={installModal.fallbackUrl}
                      target="_blank"
                      rel="noreferrer"
                      onClick={() => setInstallModal((prev) => ({ ...prev, open: false }))}
                      className="inline-flex items-center justify-center gap-1.5 rounded-lg border border-slate-300 bg-white px-3 py-2 text-xs font-semibold text-slate-800 hover:bg-slate-50 transition-colors whitespace-nowrap"
                    >
                      <ExternalLink className="h-3.5 w-3.5" />
                      <span>Play Store Web</span>
                    </a>
                  )}
                </div>
              ) : (
                <button
                  type="button"
                  onClick={() => confirmApkDownloadUrl(installModal.launchUrl, installModal.targetLabel)}
                  className="inline-flex w-full items-center justify-center gap-2 rounded-lg bg-emerald-600 px-4 py-2.5 text-xs font-semibold text-white hover:bg-emerald-700 transition-colors"
                >
                  <Download className="h-4 w-4" />
                  <span>{t.modalProceedBtn}</span>
                </button>
              )}

              <button
                type="button"
                onClick={() => setInstallModal((prev) => ({ ...prev, open: false }))}
                className="inline-flex w-full items-center justify-center rounded-lg border border-slate-200 bg-slate-50 px-4 py-2 text-xs font-medium text-slate-700 hover:bg-slate-100 transition-colors"
              >
                {t.modalCloseBtn}
              </button>
            </div>
          </div>
        </div>
      )}
    </div>
  );
}
