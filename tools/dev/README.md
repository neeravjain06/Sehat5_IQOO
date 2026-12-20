# Developer tools (not part of the app)

`llm.py` is a helper the team uses on laptops to ask a cloud model for help while building, with a spend cap. It is **not** in the APK and the app never calls it. The app has no `INTERNET` permission (the manifest removes it), so the check runs fully offline.

```bash
pip install -r tools/dev/requirements.txt
cp tools/dev/.env.example .env      # put the key in .env (git-ignored), never commit it
python3 tools/dev/llm.py            # prints the key's limit and spend
```
