# ASTRYON HOSTING

A responsive purple-and-black static hosting dashboard starter for GitHub Pages.

## Important limitations

This repository is a **frontend demo**, not a VPS or Minecraft server host. GitHub Pages serves static files only. Server cards and resource numbers are illustrative; buttons do not start, stop, provision, or connect to real Minecraft servers.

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