import pathlib,subprocess,zipfile,yaml
w=pathlib.Path('G:/CodexWork/processed-food-selling-20261128');root=pathlib.Path.cwd();deps=[root/'work/travel-paper-api.jar',w/'PixelProfiler.jar']+list((root/'work/personal-travel/deps').glob('*.jar'))
(w/'classes').mkdir(exist_ok=True)
subprocess.run(['C:/Program Files/Java/jdk-25.0.2/bin/javac.exe','-encoding','UTF-8','-cp',';'.join(map(str,deps)),'-d',str(w/'classes'),str(w/'BMSProcessedGoods.java')],check=True)
with zipfile.ZipFile(w/'BMSProcessedGoods-1.0.0.jar','w',zipfile.ZIP_DEFLATED) as z:
 for p in (w/'classes').rglob('*.class'):z.write(p,p.relative_to(w/'classes').as_posix())
 z.writestr('plugin.yml',yaml.safe_dump({'name':'BMSProcessedGoods','version':'1.0.0','main':'bms.processed.BMSProcessedGoods','api-version':'26.2','depend':['PixelProfiler','MythicMobs'],'softdepend':['SellGUI'],'commands':{'bmsgoodsadmin':{'permission':'bms.goods.admin'}},'permissions':{'bms.goods.admin':{'default':'op'}}},sort_keys=False))
 z.writestr('config.yml',(w/'products.yml').read_bytes())
print('Built', (w/'BMSProcessedGoods-1.0.0.jar').stat().st_size)
