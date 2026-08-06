# SmartRecover — AI-Powered Lost and Found Management System

**Track:** AMD AI DevMaster Hackathon — Track 2: Development and Local Deployment of Private AI Agents
**Team:** TOKEN OVERLOAD (Sineka, Suhetha S, Subhashri P)
**Institution:** V.S.B Engineering College, Karur

SmartRecover is a multi-agent AI system that automates lost-and-found item recovery for campus communities. It replaces manual noticeboard-based matching with a five-agent AI pipeline that combines natural language understanding (NLP) and computer vision (CV) to automatically match lost item reports against found item reports, with core inference optimized for local execution on AMD Radeon GPUs via the ROCm software stack.

---

## Table of Contents

- [Overview](#overview)
- [AI Agent Architecture](#ai-agent-architecture)
- [Tech Stack](#tech-stack)
- [AMD Radeon GPU / ROCm Adaptation](#amd-radeon-gpu--rocm-adaptation)
- [Project Structure](#project-structure)
- [Environment Setup](#environment-setup)
- [Dependency List](#dependency-list)
- [Execution & Usage Instructions](#execution--usage-instructions)
- [Step-by-Step Reproduction](#step-by-step-reproduction)
- [Database Schema](#database-schema)
- [Team](#team)
- [License](#license)

---

## Overview

Traditional lost-and-found systems rely on physical noticeboards, spreadsheets, or informal social media groups — none of which are searchable or capable of proactively matching a lost report against a found report. SmartRecover solves this with an automated multi-agent matching pipeline: a user submits a lost or found item report (text description + optional photo), and the system's AI agents compare it against all existing opposite-type reports using semantic text embeddings and image similarity, surfacing high-confidence matches for user notification and admin verification.

## AI Agent Architecture

| # | Agent | Responsibility |
|---|-------|-----------------|
| 1 | **Data Collection Agent** | Validates and normalizes incoming lost/found reports |
| 2 | **Image Processing Agent** | Preprocesses and extracts visual features from item photos |
| 3 | **Description Analysis Agent (NLP)** | Converts text descriptions into semantic embeddings |
| 4 | **Matching Agent** | Combines text + image similarity into a confidence score |
| 5 | **Notification Agent** | Alerts users and updates match status on confirmation |

**Minimum capability requirement (AMD Track 2):** This project implements **Local knowledge retrieval (RAG-style embedding search)**, **Multi-step task planning** (agent pipeline orchestration), and **Local multi-turn memory** (persistent match/notification state) — exceeding the 2-of-5 minimum.

## Tech Stack

| Layer | Technologies |
|---|---|
| Frontend | HTML, CSS, JavaScript, Bootstrap |
| Backend | Python, Flask |
| Database | MySQL |
| AI / ML | PyTorch, TensorFlow, OpenCV, Hugging Face Transformers |
| Models | Sentence-Transformers (MiniLM/BERT), CLIP, ResNet |
| GPU Runtime | AMD Radeon GPU + ROCm |

## AMD Radeon GPU / ROCm Adaptation

Core inference (text embedding, image embedding, and cosine-similarity scoring) is executed via PyTorch with ROCm support, so that all computationally intensive operations run on the AMD Radeon GPU rather than CPU:

```
New Report (text + image)
        |
        v
[ CPU ]  Preprocessing — text cleaning, image decode/resize (OpenCV)
        |
        v
[ AMD Radeon GPU | ROCm + PyTorch ]
   - MiniLM / BERT   -> text embedding
   - ResNet / CLIP   -> image embedding
   - batched inference across stored records
        |
        v
[ AMD Radeon GPU ]  vectorised cosine similarity scoring
        |
        v
[ CPU ]  Matching Agent — threshold check -> confirmed match
        |
        v
[ Notification Agent -> User ]
```

Lightweight sequential logic (validation, thresholding, notification dispatch) stays on CPU; all embedding generation and similarity scoring is routed to the Radeon GPU to keep the system responsive as report volume grows.

> **Note on GPU access:** If Radeon cloud GPU access was not available at submission time, this section documents the intended production inference path; local development/testing was performed on [CPU / your dev GPU — edit this line to match your actual setup] with PyTorch's device-agnostic code (`torch.device("cuda" if available else "cpu")`), so switching to ROCm requires no code changes beyond the ROCm-enabled PyTorch build.

## Project Structure

```
smartrecover/
├── app/
│   ├── __init__.py
│   ├── routes.py              # Flask routes (report, search, admin)
│   ├── models.py              # SQLAlchemy models
│   └── templates/             # HTML templates
├── static/
│   ├── css/
│   ├── js/
│   └── uploads/                # user-submitted item images
├── agents/
│   ├── data_collection_agent.py
│   ├── image_processing_agent.py
│   ├── description_analysis_agent.py
│   ├── matching_agent.py
│   └── notification_agent.py
├── database/
│   └── schema.sql
├── requirements.txt
├── config.py
├── run.py
└── README.md
```

*(Rename/adjust to match your actual repo layout before pushing.)*

## Environment Setup

**Prerequisites:**
- Python 3.10+
- MySQL 8.0+
- Git
- (Optional, for GPU acceleration) ROCm 6.x installed, on a supported AMD Radeon GPU

**1. Clone the repository**
```bash
git clone https://github.com/sineka28/smartrecover.git
cd smartrecover
```

**2. Create and activate a virtual environment**
```bash
python3 -m venv venv
source venv/bin/activate       # Linux/macOS
venv\Scripts\activate          # Windows
```

**3. Install dependencies**
```bash
pip install -r requirements.txt
```

**4. Install ROCm-enabled PyTorch (for AMD Radeon GPU inference)**
```bash
pip install torch --index-url https://download.pytorch.org/whl/rocm6.0
```
*(Skip this step and use standard `torch` from `requirements.txt` for CPU-only execution.)*

**5. Configure the database**
```bash
mysql -u root -p -e "CREATE DATABASE smartrecover;"
mysql -u root -p smartrecover < database/schema.sql
```

**6. Set environment variables**
Create a `.env` file in the project root:
```
DATABASE_URL=mysql://<user>:<password>@localhost/smartrecover
SECRET_KEY=<your-secret-key>
UPLOAD_FOLDER=static/uploads
DEVICE=cuda   # set to "cpu" if no GPU available
```

## Dependency List

```
Flask>=3.0
SQLAlchemy>=2.0
PyMySQL>=1.1
torch>=2.2
sentence-transformers>=2.5
transformers>=4.38
opencv-python>=4.9
Pillow>=10.2
scikit-learn>=1.4
python-dotenv>=1.0
```
*(Full pinned versions live in `requirements.txt`.)*

## Execution & Usage Instructions

**Start the application:**
```bash
python run.py
```
The app will be available at `http://localhost:5000`.

**Basic workflow:**
1. Register/login as a user.
2. Submit a **Report Lost Item** or **Report Found Item** form (description + optional photo).
3. The AI pipeline automatically runs in the background; when a match crosses the confidence threshold, both users are notified.
4. Log in as an admin (`/admin`) to view, verify, and resolve matches.

**Run the matching pipeline standalone (for testing/demo):**
```bash
python agents/matching_agent.py --lost-id 1 --found-id 7
```

## Step-by-Step Reproduction

To reproduce the core AI matching result shown in the demo video:

1. Complete [Environment Setup](#environment-setup) above.
2. Seed sample data: `python database/seed_demo_data.py`
3. Start the app: `python run.py`
4. Submit the sample "black wallet with college ID" lost report via the UI.
5. Submit the sample "dark brown wallet, student ID inside" found report via the UI.
6. Observe the Matching Agent flag these as a high-confidence match (similarity score printed in console / visible on the Admin Dashboard).
7. Confirm the match as admin and verify the notification is generated for both users.

## Database Schema

| Table | Key Fields |
|---|---|
| `Users` | user_id, name, email, password_hash, role, contact_number |
| `Lost_Items` | lost_id, user_id, category, description, location, date_lost, image_path, status |
| `Found_Items` | found_id, user_id, category, description, location, date_found, image_path, status |
| `Matches` | match_id, lost_id, found_id, similarity_score, match_status, verified_by |
| `Notifications` | notification_id, user_id, match_id, message, is_read, sent_at |

Full schema: [`database/schema.sql`](database/schema.sql)

## Team

**TOKEN OVERLOAD**
- Sineka — [GitHub](https://github.com/sineka28)
- Suhetha S
- Subhashri P

## License

This project is submitted for the AMD AI DevMaster Hackathon (2026). See [Rules & Conditions](https://github.com/AMD-DEV-CONTEST/Radeon-hackathon-2026-07) for entry licensing terms.
