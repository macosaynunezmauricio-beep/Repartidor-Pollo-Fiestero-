import subprocess as p
import time
import xml.etree.ElementTree as ET

PACKAGE = 'mx.pollofiestero.repartidor'
def adb(*a):
    return p.check_output(['adb', *a], text=True)
def find(text=None, missing=None):
    nodes = {}
    for _ in range(24):
        try:
            adb('shell','rm','-f','/sdcard/repartidor-ui.xml')
            adb('shell','uiautomator','dump','/sdcard/repartidor-ui.xml')
            rows = ET.fromstring(adb('shell','cat','/sdcard/repartidor-ui.xml')).iter('node')
        except (p.CalledProcessError, ET.ParseError):
            time.sleep(.5)
            continue
        nodes = {n.get('text'): n for n in rows if n.get('text')}
        # Android puede mostrar en mayúsculas las acciones del diálogo nativo.
        visible = {s.casefold(): n for s,n in nodes.items()}
        if (text is None or text.casefold() in visible) and (missing is None or missing.casefold() not in visible):
            return visible.get(text.casefold()) if text else None
        time.sleep(.3)
    raise AssertionError(f'Esperado {text!r}; ausente {missing!r}; visible: {list(nodes)}')
def tap(text):
    import re
    x,y,r,b = map(int,re.findall(r'\d+',find(text).get('bounds')))
    adb('shell','input','tap',str((x+r)//2),str((y+b)//2))

adb('install','-r','app/build/outputs/apk/debug/app-debug.apk')
adb('shell','wm','size','1080x2160')
adb('shell','wm','density','420')
adb('shell','am','start','-W','-n',PACKAGE+'/.MainActivity')
tap('Probar con pedidos ficticios')
find('DEMO · Datos ficticios')
find('Folio 0007')
tap('En prep. · 1')
find('Folio 0009', missing='Folio 0007')
tap('Folio 0009')
find('Calle de ejemplo 300')
find('Cobro por confirmar con caja')
adb('shell','input','swipe','520','1640','520','600','350')
tap('Revisar búsqueda')
find('Calle de ejemplo 300, Colonia de ejemplo')
tap('Cancelar')
tap('Copiar dirección')
time.sleep(1)
adb('shell','input','swipe','520','630','520','1640','350')
# El detalle debe admitir una captura normal y continuar abierto al volver.
shot=p.check_output(['adb','exec-out','screencap','-p'])
assert shot.startswith(b'\x89PNG') and len(shot)>10000
# Esperar a que otra actividad haya tomado el foco antes de regresar.
# Enviar HOME y relanzar de inmediato deja al launcher encima en API 36.
def wait_focus(package):
    for _ in range(40):
        focus=adb('shell','dumpsys','activity','activities')
        if any(package+'/' in line and ('ResumedActivity' in line or 'mResumed' in line)
               for line in focus.splitlines()): return
        windows=adb('shell','dumpsys','window')
        if any(package+'/' in line and 'mCurrentFocus=' in line for line in windows.splitlines()): return
        time.sleep(.25)
    raise AssertionError('No llegó al frente '+package)
adb('shell','am','start','-W','-a','android.settings.SETTINGS')
wait_focus('com.android.settings')
adb('shell','input','keyevent','4')
wait_focus(PACKAGE)
find('Calle de ejemplo 300')
tap('Volver a pedidos')
tap('Listos · 2')
tap('Folio 0008')
find('Pagado · No cobrar')
adb('shell','input','keyevent','4')
find('Folio 0007')
print('APK instalada: demo, filtros, folios, domicilio y cobro verificados.')
