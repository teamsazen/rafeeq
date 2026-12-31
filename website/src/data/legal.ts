// The privacy policy and terms the site shows (English), from the app's legal.json.
import content from '../../../android/app/src/main/assets/legal.json';

type Doc = { title: string; updated: string; sections: { title: string; body: string }[] };

export function legal(kind: 'privacy' | 'terms'): Doc {
  return content[kind].en as Doc;
}
