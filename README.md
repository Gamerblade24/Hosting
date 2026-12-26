# ASTRYON HOSTING

ASTRYON HOSTING is a purple-and-black dashboard frontend plus a backend API scaffold.

## Important limitations

This repository contains a **static GitHub Pages frontend** and a **Node.js API scaffold**. It is not a VPS or a running Minecraft host. GitHub Pages serves static files only. Server cards and resource numbers are illustrative; buttons do not start, stop, provision, or connect to real Minecraft servers.

A real hosting service needs a separately operated backend/node with persistent compute, storage, networking, authentication, and secure APIs. Never put server passwords, API tokens, Discord bot tokens, or other secrets in frontend files.

## Deploy with GitHub Pages

1. Open **Settings → Pages**.
2. Under **Build and deployment**, choose **GitHub Actions**.
3. Open **Actions** and wait for the workflow named "Deploy ASTRYON HOSTING to GitHub Pages" to finish successfully.
4. Your site will be available at `https://GITHUB-USERNAME.github.io/Hosting/`.

If Pages is not enabled automatically, open **Settings → Pages** and confirm the deployment source is GitHub Actions.

## Project structure

```text
Hosting/
├── index.html
├── assets/
│   ├── app.js
│   └── style.css
├── .github/
│   └── workflows/
│       └── pages.yml
├── .nojekyll
└── README.md
```

## Next stage

Connect a real backend only after choosing a secure hosting node. Keep the node API private, use HTTPS, authenticate every request, and enforce server resource limits on the backend—not in browser JavaScript.