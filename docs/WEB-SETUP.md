# Put the dashboard online

About 20 minutes, once. Everything here can use the free plans. Type the secrets only into Vercel, never into a chat or this repository.

**1. Vercel: make the project**

1. Open [vercel.com/new](https://vercel.com/new) and import `slef360` from GitHub.
2. Next to Root Directory choose **Edit** and select `web`.
3. Tap **Deploy**. Note the address, such as `https://something.vercel.app`. The page says that it is not set up yet.

**2. Neon: make the database**

1. In [the Neon console](https://console.neon.tech) create a project.
2. Choose **Connect** and copy the connection string twice: once with connection pooling on (its host contains `-pooler`) and once with it off.

**3. Google: make the sign-in**

1. Open [Google Auth Platform](https://console.cloud.google.com/auth/overview), create a project and choose **Get started**. Name the app FocusForge.
2. As audience choose **Personal** if it is offered: then only the Google account you are using now can sign in. Otherwise choose **External**.
3. Under Clients choose **Create client**, type **Web application**.
4. Under Authorized redirect URIs add your address followed by `/api/auth/callback/google`, for example `https://something.vercel.app/api/auth/callback/google`.
5. Choose **Create** and keep the page open. The client secret is shown only now.

**4. Vercel: fill in the settings**

In the project open Settings, Environment Variables. Add these for **Production** only:

| Name | Value |
|---|---|
| `DATABASE_URL` | Neon's string with pooling |
| `DATABASE_URL_UNPOOLED` | Neon's string without pooling |
| `GOOGLE_CLIENT_ID` | From Google |
| `GOOGLE_CLIENT_SECRET` | From Google |
| `BETTER_AUTH_URL` | Your address, without a slash at the end |
| `BETTER_AUTH_SECRET` | At least 40 random letters and digits, for example from a password manager |
| `ALLOWED_EMAILS` | The Google address that you sign in with |

Then open Deployments and choose **Redeploy** on the newest one. This also creates the tables.

**5. Phone**

Install the newest app. Open Profile, Sync, type your address, tap Connect, sign in and agree.
