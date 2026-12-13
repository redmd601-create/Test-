# Firebase Setup & Security Rules — Anime Galaxy Network

## Firebase Console Checklist
1. Open the **anime-galaxy-network** project in the Firebase Console.
2. Go to **Authentication → Sign-in method** and enable **Email/Password**.
3. Go to **Realtime Database** and verify the database exists at `https://anime-galaxy-network-default-rtdb.firebaseio.com`.
4. Open the **Rules** tab in **Realtime Database**, paste the JSON rules below, and click **Publish**.
5. Sign up with your first account inside the app — the atomic transaction on `/meta/adminCreated` automatically grants that first account the `admin` role.

## Realtime Database Security Rules (Ready to Paste)

```json
{
  "rules": {
    "meta": {
      "adminCreated": {
        ".read": true,
        ".write": "auth != null && !data.exists() && newData.val() === true"
      }
    },
    "users": {
      ".read": "auth != null && root.child('users').child(auth.uid).child('role').val() === 'admin'",
      "$uid": {
        ".read": "auth != null && (auth.uid === $uid || root.child('users').child(auth.uid).child('role').val() === 'admin')",
        ".write": "auth != null && ((auth.uid === $uid && !data.exists() && newData.child('banned').val() === false && (newData.child('role').val() === 'user' || (newData.child('role').val() === 'admin' && root.child('meta/adminCreated').val() === true))) || root.child('users').child(auth.uid).child('role').val() === 'admin')"
      }
    },
    "categories": {
      ".read": true,
      ".write": "auth != null && root.child('users').child(auth.uid).child('role').val() === 'admin'"
    },
    "anime": {
      ".read": true,
      ".write": "auth != null && root.child('users').child(auth.uid).child('role').val() === 'admin'"
    },
    "episodes": {
      ".read": true,
      ".write": "auth != null && root.child('users').child(auth.uid).child('role').val() === 'admin'"
    },
    "banners": {
      ".read": true,
      ".write": "auth != null && root.child('users').child(auth.uid).child('role').val() === 'admin'"
    },
    "userData": {
      "$uid": {
        ".read": "auth != null && auth.uid === $uid",
        ".write": "auth != null && auth.uid === $uid"
      }
    },
    "reports": {
      ".read": "auth != null && root.child('users').child(auth.uid).child('role').val() === 'admin'",
      "$reportId": {
        ".write": "auth != null && (!data.exists() || root.child('users').child(auth.uid).child('role').val() === 'admin')"
      }
    }
  }
}
```
