"""Shared Claude helper. All LLM calls go through ask_opus() so the budget cap applies."""
import os
import requests
from dotenv import load_dotenv
from openai import OpenAI, APIStatusError

load_dotenv()
KEY = os.environ["OPENROUTER_API_KEY"]
client = OpenAI(base_url="https://openrouter.ai/api/v1", api_key=KEY)

MODEL = "anthropic/claude-opus-5.5"
MY_BUDGET = 5.00   # team-wide cap in USD (organiser limit is $50)
BUFFER = 0.10      # stop slightly early, usage can lag


def key_status():
    r = requests.get("https://openrouter.ai/api/v1/key",
                     headers={"Authorization": f"Bearer {KEY}"})
    r.raise_for_status()
    return r.json()["data"]


def ask_opus(messages, max_tokens=1500):
    spent = key_status()["usage"]
    if spent >= MY_BUDGET - BUFFER:
        return f"Stopped: ${spent:.2f} spent, the ${MY_BUDGET:.0f} team limit is reached."
    try:
        resp = client.chat.completions.create(
            model=MODEL, max_tokens=max_tokens, messages=messages
        )
        return resp.choices[0].message.content
    except APIStatusError as e:
        if e.status_code in (402, 403):
            return "OpenRouter refused: key limit reached or model not allowed on this key."
        raise


if __name__ == "__main__":
    d = key_status()
    print(f"Key OK | limit ${d['limit']} | used ${d['usage']:.4f}")
    print(ask_opus([{"role": "user", "content": "Say hi in one line"}]))
    print(f"Used now: ${key_status()['usage']:.4f}")
