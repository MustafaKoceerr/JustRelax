# Legal pages

The source of the pages the app links to from Settings: `cdn.mustafakoceerr.com/legal/<language>/privacy-policy.html` and `terms-conditions.html` (`RemoteEndpoints`). There is one file per app language, and all of them say the same thing. When one changes, change all 12 and update the effective date.

The AI screen's notice has to match what the policy says about OpenAI: on Android it is the always-visible line under the text box (`ai_data_notice_line` in `feature/ai/ui`), and on iOS the dialog before the first mix (`ai_data_notice_*`, `tools/strings/ios-only/ai`). The consent card on the home screen (`ConsentCard`, `feature/settings/ui`) has to match what the policy says about usage data and crash reports.

Publish (from `server/api-proxy`, where wrangler is logged in):
```
for l in en tr de es fr hi it ja ko nl pt sv; do for page in privacy-policy terms-conditions; do
  npx wrangler r2 object put justrelax-assets/legal/$l/$page.html \
    --file ../../docs/legal/$l/$page.html \
    --content-type "text/html; charset=utf-8" --cache-control "public, max-age=3600" --remote
done; done
```
`delete-data.html` is the data deletion link given in Play Console's data safety form: one page, in English and Turkish. Its retention periods have to match the policy. Publish it the same way:
```
npx wrangler r2 object put justrelax-assets/legal/delete-data.html \
  --file ../../docs/legal/delete-data.html \
  --content-type "text/html; charset=utf-8" --cache-control "public, max-age=3600" --remote
```
Then purge the changed URLs from the Cloudflare cache (zone `mustafakoceerr.com`); otherwise the old page stays up to an hour.

The policy has to match what the app sends; `docs/play-data-safety.md` lists the data flows.
