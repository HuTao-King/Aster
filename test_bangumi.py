import gzip,json,unittest
from unittest.mock import patch
from pathlib import Path
import bangumi
class Index(unittest.TestCase):
 def test_catalog(self):
  data=json.loads(gzip.decompress((Path(__file__).parent/'bangumi.gz').read_bytes()))
  for kind in ('1','4'):
   rows=data[kind]
   self.assertGreater(len(rows),100)
   self.assertEqual(len(rows),len({row[0] for row in rows}))
   self.assertTrue(all(len(row)==6 and row[0]>0 and row[1] for row in rows))
 def test_missing(self):
  with patch.object(bangumi.subprocess,'check_output',return_value=b'{"code":0,"data":{"num":1,"list":[],"total":4}}'):
   with self.assertRaises(ValueError):bangumi.request(1,1,None)
 def test_duplicate(self):
  row=dict(season_id=1,title='A')
  with patch.object(bangumi,'page',return_value=dict(list=[row,row],has_next=0,total=2)):
   with self.assertRaises(RuntimeError):bangumi.collect(4)
 def test_pages(self):
  pages=[dict(list=[dict(season_id=i,title='番剧')],has_next=int(i==1),total=2) for i in (1,2)]
  with patch.object(bangumi,'page',side_effect=pages), patch.object(bangumi.time,'sleep'):
   self.assertEqual([x[0] for x in bangumi.collect(1)],[1,2])
if __name__=='__main__':unittest.main()
