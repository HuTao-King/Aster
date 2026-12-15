import base64,json,unittest,sys,tempfile
from pathlib import Path
from unittest.mock import patch
import catalog

class CatalogTests(unittest.TestCase):
 def setUp(self):
  self.rows=json.loads((catalog.HERE/'catalog.json').read_text())
 def test_assets(self):
  self.assertEqual(len({x['id'] for x in self.rows}),len(self.rows))
  self.assertEqual(len({x['title'].casefold() for x in self.rows}),len(self.rows))
  for r in self.rows:
   self.assertRegex(r['license'],catalog.LICENSE)
   self.assertTrue(r['url'].startswith('https://archive.org/download/'+r['id']+'/'))
   self.assertTrue(r['url'].endswith('.mp4'))
   self.assertTrue(base64.b64decode(r['cover'],validate=True).startswith(b'\xff\xd8'))
   self.assertLessEqual(len(r['cover']),140000)
 def test_filter(self):
  d=dict(title='Spring Open Movie',creator='Blender Animation Studio',licenseurl='https://creativecommons.org/licenses/by/4.0/')
  self.assertTrue(catalog.allowed(d))
  for override in [dict(title='Spring Trailer'),dict(creator='unverified'),dict(licenseurl='https://example.com/')]:
   self.assertFalse(catalog.allowed({**d,**override}))
 def test_alias(self):
  self.assertEqual(catalog.identity('Big Buck Bunny 4K'),catalog.identity('Big Buck Bunny (2008)'))
  self.assertNotEqual(catalog.identity('Morevna episode 3'),catalog.identity('Morevna episode 4'))
 def test_duplicate_and_failure(self):
  with tempfile.TemporaryDirectory() as td:
   path=Path(td)/'catalog.json'
   catalog.write(path,self.rows)
   before=path.read_bytes()
   docs=[dict(identifier=k,title=t,creator='Blender Foundation',licenseurl='https://creativecommons.org/licenses/by/3.0/') for k,t in [('duplicate','Big Buck Bunny'),('missing','Unknown short')]]
   with patch.object(sys,'argv',['catalog.py','--output',str(path)]),patch.object(catalog,'search',return_value=docs),patch.object(catalog,'load',side_effect=ValueError()) as load:
    catalog.main()
    load.assert_called_once_with(docs[1])
   self.assertEqual(path.read_bytes(),before)
if __name__=='__main__':unittest.main()
