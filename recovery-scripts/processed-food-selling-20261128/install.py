import os,sys,pathlib,zipfile,json
os.environ['BMS_RPG_PANEL_TOKEN']='REDACTED_SECRET';sys.path.insert(0,'work');import rpg_panel as p
w=pathlib.Path('G:/CodexWork/processed-food-selling-20261128')
assert 'BMSProcessedGoods-1.0.0.jar' not in p.listing('/plugins')
backup=w/'processed-goods-before-20261128.zip'
with zipfile.ZipFile(backup,'w',zipfile.ZIP_DEFLATED) as z:
 for f in ['/plugins/PixelProfiler/shops/market/farming.yml','/plugins/PixelProfiler/shops/market/brewing.yml','/plugins/SellGUI/config.yml']:
  data=p.read(f);assert data==(w/f.strip('/').replace('/','__')).read_bytes();z.writestr(f.lstrip('/'),data)
 z.writestr('restore-notes.txt','Remove BMSProcessedGoods plugin/config and new market cooking/brewery/potion sales menus; restore the two navigation files. Original item and recipe definitions remain untouched.')
p.upload_new('/BMS_Backups',{backup.name:backup.read_bytes()})
p.upload_new('/plugins',{'BMSProcessedGoods-1.0.0.jar':(w/'BMSProcessedGoods-1.0.0.jar').read_bytes()})
p.command('minecraft:save-all flush');p.command('minecraft:stop');print('Backup saved on PC/server; helper uploaded; clean backend shutdown requested.')
