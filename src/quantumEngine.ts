export type StandardActionKind = 'CALL' | 'SEND_SMS' | 'INSTALL' | 'OPEN_URL' | 'QUERY';

export interface ParsedStandardAction {
  kind: StandardActionKind;
  target: string;
  body: string;
  launchUrl: string;
  playWebUrl?: string;
}

export interface QuantumAiResult {
  query: string;
  sha256Base64: string;
  quantumCounts: { '00': number; '11': number };
  aiScore: number;
  finalAnswer: string;
  action: ParsedStandardAction;
  source: 'remote' | 'browser';
}

const KNOWN_PACKAGES: Record<string, string> = {
  telegram: 'org.telegram.messenger',
  ቴሌግራም: 'org.telegram.messenger',
  whatsapp: 'com.whatsapp',
  ዋትስአፕ: 'com.whatsapp',
  tiktok: 'com.zhiliaoapp.musically',
  youtube: 'com.google.android.youtube',
  facebook: 'com.facebook.katana',
  instagram: 'com.instagram.android',
  messenger: 'com.facebook.orca',
  chrome: 'com.android.chrome',
  gmail: 'com.google.android.gm',
  telebirr: 'cn.tydic.ethiopay',
  cbe: 'com.combanketh.mobilebanking',
};

export async function sha256Base64(input: string): Promise<string> {
  const bytes = new TextEncoder().encode(input);
  const digest = await crypto.subtle.digest('SHA-256', bytes);
  const view = new Uint8Array(digest);
  let bin = '';
  for (let i = 0; i < view.length; i++) {
    bin += String.fromCharCode(view[i]);
  }
  return btoa(bin);
}

/**
 * Simulates Qiskit Bell State:
 * qc = QuantumCircuit(2); qc.h(0); qc.cx(0, 1); qc.measure_all() over 1024 shots,
 * plus NumPy dot([0.85, 0.92], [1.0, 0.5]) -> 1.31
 */
export function simulateBellAndNeuralScore(seedInput: string): {
  counts: { '00': number; '11': number };
  aiScore: number;
} {
  let state = 2166136261 >>> 0;
  for (let i = 0; i < seedInput.length; i++) {
    state ^= seedInput.charCodeAt(i);
    state = Math.imul(state, 16777619) >>> 0;
  }

  let count00 = 0;
  let count11 = 0;
  for (let shot = 0; shot < 1024; shot++) {
    state ^= state << 13;
    state ^= state >>> 17;
    state ^= state << 5;
    if ((state & 1) === 0) {
      count00++;
    } else {
      count11++;
    }
  }

  const weights = [0.85, 0.92];
  const inputs = [1.0, 0.5];
  const aiScore = Math.round((weights[0] * inputs[0] + weights[1] * inputs[1]) * 100) / 100;
  return {
    counts: { '00': count00, '11': count11 },
    aiScore,
  };
}

export function parseStandardAndroidCommand(raw: string): ParsedStandardAction {
  const trimmed = raw.trim();
  const lower = trimmed.toLowerCase();

  // 1. INSTALL (Play Store package deep-link or search without Accessibility/ADB)
  if (lower.startsWith('install ') || lower.startsWith('search app ') || trimmed.includes('ጫን')) {
    const appQuery = trimmed
      .replace(/^(install|search app)\s+/i, '')
      .replace(/ጫን/g, '')
      .replace(/from play store/i, '')
      .trim();
    const mappedPkg = KNOWN_PACKAGES[appQuery.toLowerCase()] || '';
    const isExplicitPkg = appQuery.includes('.') && !appQuery.includes(' ');
    const pkg = mappedPkg || (isExplicitPkg ? appQuery : '');
    const launchUrl = pkg
      ? `market://details?id=${encodeURIComponent(pkg)}`
      : `market://search?q=${encodeURIComponent(appQuery)}&c=apps`;
    const playWebUrl = pkg
      ? `https://play.google.com/store/apps/details?id=${encodeURIComponent(pkg)}`
      : `https://play.google.com/store/search?q=${encodeURIComponent(appQuery)}&c=apps`;

    return {
      kind: 'INSTALL',
      target: pkg || appQuery,
      body: '',
      launchUrl,
      playWebUrl,
    };
  }

  // 2. SEND SMS (Standard smsto: Intent without SEND_SMS permission)
  const ussdMatch = trimmed.match(/(\*[\d*#]+#)/);
  const phoneMatch = trimmed.match(/(\+?\d[\d\s()-]{5,}\d)/);
  if ((lower.startsWith('send ') || lower.startsWith('sms ') || trimmed.includes('ላክ')) && phoneMatch) {
    const number = phoneMatch[1].replace(/[\s()-]/g, '');
    const afterPhone = trimmed.slice((phoneMatch.index ?? 0) + phoneMatch[1].length).trim();
    const body =
      afterPhone ||
      trimmed
        .replace(phoneMatch[1], '')
        .replace(/^(send|sms)\s*/i, '')
        .replace(/ላክ/g, '')
        .trim();

    const encodedBody = encodeURIComponent(body);
    return {
      kind: 'SEND_SMS',
      target: number,
      body,
      launchUrl: body ? `smsto:${number}?body=${encodedBody}` : `smsto:${number}`,
    };
  }

  // 3. CALL or USSD (Standard tel: Dialer Intent without CALL_PHONE permission)
  if (lower.startsWith('call ') || lower.startsWith('dial ') || trimmed.includes('ደውል') || ussdMatch) {
    const cleanedText = trimmed
      .replace(/^(call|dial)\s+/i, '')
      .replace(/ደውል/g, '')
      .replace(/\s+(?:and\s+(?:tap|press|click|dial|send).*|at\s+\d{1,2}(?::\d{2})?(?:\s*(?:am|pm))?.*)$/i, '')
      .trim();
    const number = ussdMatch
      ? ussdMatch[1].replace(/\s+/g, '')
      : phoneMatch
        ? phoneMatch[1].replace(/[\s()-]/g, '')
        : cleanedText;
    return {
      kind: 'CALL',
      target: number,
      body: '',
      launchUrl: `tel:${encodeURIComponent(number)}`,
    };
  }

  // 4. OPEN URL
  if (lower.startsWith('open http') || lower.startsWith('http://') || lower.startsWith('https://')) {
    const url = trimmed.replace(/^open\s+/i, '').trim();
    return {
      kind: 'OPEN_URL',
      target: url,
      body: '',
      launchUrl: url,
    };
  }

  return {
    kind: 'QUERY',
    target: trimmed,
    body: '',
    launchUrl: '',
  };
}

export async function runUnifiedQuantumPipeline(
  query: string,
  optionalEndpoint?: string
): Promise<QuantumAiResult> {
  const cleanQuery = query.trim();
  const hash = await sha256Base64(cleanQuery);
  const parsedAction = parseStandardAndroidCommand(cleanQuery);

  const endpoint = optionalEndpoint?.trim();
  if (endpoint) {
    try {
      const res = await fetch(endpoint, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ query: cleanQuery }),
      });
      if (res.ok) {
        const data = await res.json();
        if (data && typeof data.result === 'string') {
          const sim = simulateBellAndNeuralScore(cleanQuery + hash);
          return {
            query: cleanQuery,
            sha256Base64: data.hash || hash,
            quantumCounts: data.quantum_counts || sim.counts,
            aiScore: typeof data.ai_score === 'number' ? data.ai_score : sim.aiScore,
            finalAnswer: data.result,
            action: parsedAction,
            source: 'remote',
          };
        }
      }
    } catch {
      // Fall back to local Web Crypto + Bell-State simulation when remote server is offline
    }
  }

  const { counts, aiScore } = simulateBellAndNeuralScore(cleanQuery + hash);
  const finalAnswer = `AI ውሳኔ: ${aiScore} | Quantum: {'00': ${counts['00']}, '11': ${counts['11']}} | Crypto ተረጋግጧል`;

  return {
    query: cleanQuery,
    sha256Base64: hash,
    quantumCounts: counts,
    aiScore,
    finalAnswer,
    action: parsedAction,
    source: 'browser',
  };
}
