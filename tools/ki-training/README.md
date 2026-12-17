# KI-Assistent trainieren (FunctionGemma 270M)

Dieser Ordner enthält alles, um das kleine KI-Modell für MEGA Untis in Google Colab nachzutrainieren.
Das fertige Modell wird **nicht** in die App gepackt, sondern erst heruntergeladen, wenn jemand die KI-Funktionen einschaltet.

- `tools.json` – die Funktionen, die das Modell aufrufen kann (dieselbe Liste nutzt die App)
- `generate_dataset.py` – erzeugt die deutschen Trainings- und Prüfsätze
- `MEGA_Untis_KI_Training.ipynb` – das Colab-Notizbuch (Training, Prüfung, Umwandlung in `.litertlm`)

**In Colab öffnen:**
https://colab.research.google.com/github/consti75/BetterUntis/blob/claude/kind-pasteur-da9g5g/tools/ki-training/MEGA_Untis_KI_Training.ipynb

Das Modell beruht auf FunctionGemma. Gemma is provided under and subject to the Gemma Terms of Use found at ai.google.dev/gemma/terms
