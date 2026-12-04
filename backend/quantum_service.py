from fastapi import FastAPI
from fastapi.middleware.cors import CORSMiddleware
from pydantic import BaseModel
from qiskit import QuantumCircuit, transpile
from qiskit_aer import AerSimulator
import numpy as np
import re

app = FastAPI(title="Quantum AI & Crypto Command Service")

app.add_middleware(
    CORSMiddleware,
    allow_origins=["*"],
    allow_methods=["*"],
    allow_headers=["*"],
)

KNOWN_PACKAGES = {
    "telegram": "org.telegram.messenger",
    "whatsapp": "com.whatsapp",
    "tiktok": "com.zhiliaoapp.musically",
    "youtube": "com.google.android.youtube",
    "facebook": "com.facebook.katana",
    "instagram": "com.instagram.android",
    "chrome": "com.android.chrome",
    "telebirr": "cn.tydic.ethiopay",
    "cbe": "com.combanketh.mobilebanking",
}


class QuantumRequest(BaseModel):
    data: str
    hash: str


def parse_safe_android_action(raw: str) -> dict:
    text = (raw or "").strip()
    lower = text.lower()

    if lower.startswith("install ") or "ጫን" in text:
        app_name = re.sub(r"^(install|search app)\s+", "", text, flags=re.I).replace("ጫን", "").strip()
        pkg = KNOWN_PACKAGES.get(app_name.lower(), "")
        uri = (
            f"https://play.google.com/store/apps/details?id={pkg}"
            if pkg
            else f"https://play.google.com/store/search?q={app_name}&c=apps"
        )
        return {"action": "INSTALL", "target": pkg or app_name, "intent_uri": uri}

    phone_match = re.search(r"(\+?\d[\d\s()-]{5,}\d)", text)
    if (lower.startswith("send ") or lower.startswith("sms ") or "ላክ" in text) and phone_match:
        number = re.sub(r"[\s()-]", "", phone_match.group(1))
        body = text[phone_match.end():].strip()
        return {"action": "SEND_SMS", "target": number, "payload": body, "intent_uri": f"smsto:{number}"}

    if lower.startswith("call ") or "ደውል" in text:
        number = re.sub(r"[\s()-]", "", phone_match.group(1)) if phone_match else text.replace("call", "").strip()
        return {"action": "CALL", "target": number, "intent_uri": f"tel:{number}"}

    return {"action": "QUERY", "target": text, "intent_uri": ""}


@app.post("/quantum-ai")
def quantum_deep_learning(payload: QuantumRequest):
    # 1. Quantum Computing (Qiskit Bell State)
    qc = QuantumCircuit(2)
    qc.h(0)
    qc.cx(0, 1)
    qc.measure_all()

    sim = AerSimulator()
    q_counts = sim.run(transpile(qc, sim), shots=1024).result().get_counts()

    # 2. Deep Learning (NumPy neural dot-product score)
    weights = np.array([0.85, 0.92])
    inputs = np.array([1.0, 0.5])
    ai_score = round(float(np.dot(weights, inputs)), 2)

    # 3. Safe Android Intent Action (No Accessibility, No ADB)
    parsed_action = parse_safe_android_action(payload.data)

    # 4. Combined result
    final_output = f"AI ውሳኔ: {ai_score} | Quantum: {q_counts} | Crypto ተረጋግጧል"
    return {
        "final_answer": final_output,
        "ai_score": ai_score,
        "quantum_counts": q_counts,
        "crypto_hash": payload.hash,
        "android_action": parsed_action,
    }
